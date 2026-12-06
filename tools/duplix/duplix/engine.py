"""High-level duplicate triage, open-issue bulk scan, and historical dry-run audit."""

from __future__ import annotations

import json
import time
from collections.abc import Sequence
from datetime import UTC, datetime, timedelta
from pathlib import Path
from typing import Any, Protocol

from duplix.comments import (
    COMMENT_MARKER,
    compute_matches_digest,
    extract_comment_digest,
    render_duplicate_comment,
)
from duplix.config import DuplixConfig
from duplix.models import (
    AuditSummary,
    DuplicateCandidate,
    IssueComment,
    IssueRecord,
    PreparedIssue,
    TriageOutcome,
)
from duplix.normalizer import prepare_issue
from duplix.scorer import rank_candidates, select_top_matches
from duplix.security import redact_sensitive_text


class IssueGateway(Protocol):
    @property
    def repository(self) -> str: ...

    def get_issue(self, issue_number: int) -> IssueRecord: ...

    def list_issues(self, state: str, sort: str, limit: int) -> tuple[IssueRecord, ...]: ...

    def list_issue_comments(self, issue_number: int, limit: int = 200) -> tuple[IssueComment, ...]: ...

    def create_comment(self, issue_number: int, body: str) -> int: ...

    def update_comment(self, comment_id: int, body: str) -> None: ...

    def ensure_label(self, name: str, color: str, description: str) -> None: ...

    def add_label(self, issue_number: int, label_name: str) -> None: ...

    def remove_label(self, issue_number: int, label_name: str) -> None: ...


class DuplixEngine:
    """Autonomous duplicate detection and non-destructive triage engine."""

    def __init__(
        self,
        config: DuplixConfig,
        gateway: IssueGateway | None = None,
        *,
        now_utc: datetime | None = None,
    ) -> None:
        self._config = config
        self._gateway = gateway
        self._now = now_utc or datetime.now(UTC)
        self._prepared_cache: dict[tuple[int, str, str], PreparedIssue] = {}
        self._label_ensured = False

    @property
    def config(self) -> DuplixConfig:
        return self._config

    def _prepare(self, issue: IssueRecord) -> PreparedIssue:
        key = (issue.number, issue.title, len(issue.body), issue.body[:128])
        cached = self._prepared_cache.get(key)
        if cached is not None and cached.record.body == issue.body:
            return cached
        prepared = prepare_issue(issue, self._config)
        self._prepared_cache[key] = prepared
        return prepared

    def check_target_exclusion(self, issue: IssueRecord) -> str:
        if issue.is_pull_request:
            return "pull_request"
        if issue.state != "open":
            return "not_open"
        if self._config.exclusions.ignore_bots and (
            issue.author_type.casefold() == "bot" or issue.author_login.casefold().endswith("[bot]")
        ):
            return "bot_author"
        if issue.author_login.casefold() in self._config.exclusions.ignore_authors:
            return "excluded_author"
        if issue.labels & self._config.exclusions.ignore_labels:
            return "excluded_label"
        lowered_title = issue.title.lstrip().casefold()
        if any(lowered_title.startswith(prefix) for prefix in self._config.exclusions.ignore_title_prefixes):
            return "excluded_title_prefix"
        return ""

    def is_eligible_candidate(self, candidate: IssueRecord, target: IssueRecord) -> bool:
        if candidate.is_pull_request or candidate.number == target.number:
            return False
        if self._config.history.only_match_older and candidate.number >= target.number:
            return False
        if candidate.state_reason in {"duplicate", "not_planned"}:
            return False
        if candidate.labels & self._config.exclusions.skip_candidate_labels:
            return False
        dup_label_norm = self._config.comments.duplicate_label.casefold()
        if dup_label_norm in candidate.labels and candidate.state != "open":
            return False
        if candidate.state == "open":
            return self._config.history.include_open
        if not self._config.history.include_closed:
            return False
        reference_time = target.created_at or self._now
        cutoff = reference_time - timedelta(days=self._config.history.closed_lookback_days)
        if candidate.closed_at is None:
            return True
        return candidate.closed_at >= cutoff

    def evaluate_issue(
        self,
        target: IssueRecord,
        corpus: Sequence[IssueRecord],
    ) -> tuple[DuplicateCandidate, ...]:
        prepared_target = self._prepare(target)
        eligible: list[PreparedIssue] = []
        background: list[PreparedIssue] = []

        for item in corpus:
            if item.number == target.number or item.is_pull_request:
                continue
            prepared_item = self._prepare(item)
            if self.is_eligible_candidate(item, target):
                eligible.append(prepared_item)
            else:
                background.append(prepared_item)

        ranked = rank_candidates(
            query=prepared_target,
            candidates=eligible,
            config=self._config,
            background_corpus=background[:250],
        )
        return select_top_matches(ranked, self._config)

    def _find_trusted_duplix_comment(
        self,
        comments: Sequence[IssueComment],
    ) -> IssueComment | None:
        trusted_logins = self._config.security.trusted_bot_logins
        for comment in reversed(comments):
            if COMMENT_MARKER not in comment.body:
                continue
            login_norm = comment.author_login.casefold()
            is_trusted = (
                comment.author_type.casefold() == "bot"
                or login_norm.endswith("[bot]")
                or login_norm in trusted_logins
            )
            if is_trusted:
                return comment
        return None

    def _load_corpus(self) -> tuple[IssueRecord, ...]:
        if self._gateway is None:
            raise RuntimeError("A GitHub IssueGateway is required to load repository issues.")
        open_issues = (
            self._gateway.list_issues("open", "created", self._config.history.max_open_issues)
            if self._config.history.include_open
            else ()
        )
        closed_issues = (
            self._gateway.list_issues("closed", "updated", self._config.history.max_closed_issues)
            if self._config.history.include_closed and self._config.history.max_closed_issues > 0
            else ()
        )
        by_number: dict[int, IssueRecord] = {}
        for item in (*closed_issues, *open_issues):
            by_number[item.number] = item
        return tuple(by_number.values())

    def _reconcile_issue(
        self,
        target: IssueRecord,
        matches: tuple[DuplicateCandidate, ...],
        *,
        dry_run: bool,
    ) -> TriageOutcome:
        dup_label = self._config.comments.duplicate_label
        dup_label_norm = dup_label.casefold()
        has_dup_label = dup_label_norm in target.labels
        preview = render_duplicate_comment(matches, self._config.comments) if matches else ""

        if dry_run or self._gateway is None:
            action = "would_flag" if matches else "clean"
            return TriageOutcome(
                target_issue=target,
                matches=matches,
                action=action,
                dry_run=True,
                comment_preview=preview,
            )

        existing_comments = self._gateway.list_issue_comments(target.number)
        existing_bot_comment = self._find_trusted_duplix_comment(existing_comments)

        if not matches:
            label_removed = False
            comment_updated = False
            if has_dup_label and self._config.comments.remove_label_when_unmatched:
                self._gateway.remove_label(target.number, dup_label)
                label_removed = True
            if existing_bot_comment is not None and self._config.comments.retract_comment_when_unmatched:
                retracted_digest = compute_matches_digest((), self._config.comments)
                current_digest = extract_comment_digest(existing_bot_comment.body)
                if current_digest != retracted_digest:
                    retracted_body = render_duplicate_comment((), self._config.comments)
                    self._gateway.update_comment(existing_bot_comment.comment_id, retracted_body)
                    comment_updated = True
            action = "retracted" if (label_removed or comment_updated) else "clean"
            return TriageOutcome(
                target_issue=target,
                matches=(),
                action=action,
                dry_run=False,
                label_removed=label_removed,
                comment_updated=comment_updated,
            )

        label_applied = False
        if not has_dup_label:
            if not self._label_ensured:
                self._gateway.ensure_label(
                    dup_label,
                    self._config.comments.label_color,
                    self._config.comments.label_description,
                )
                self._label_ensured = True
            self._gateway.add_label(target.number, dup_label)
            label_applied = True

        desired_digest = compute_matches_digest(matches, self._config.comments)
        comment_created = False
        comment_updated = False

        if existing_bot_comment is None:
            self._gateway.create_comment(target.number, preview)
            comment_created = True
            action = "flagged"
        else:
            existing_digest = extract_comment_digest(existing_bot_comment.body)
            if existing_digest != desired_digest and self._config.comments.update_existing:
                self._gateway.update_comment(existing_bot_comment.comment_id, preview)
                comment_updated = True
                action = "updated"
            else:
                action = "unchanged"

        return TriageOutcome(
            target_issue=target,
            matches=matches,
            action=action,
            dry_run=False,
            label_applied=label_applied,
            comment_created=comment_created,
            comment_updated=comment_updated,
            comment_preview=preview,
        )

    def triage_single_issue(
        self,
        issue_number: int,
        *,
        dry_run: bool | None = None,
        corpus: Sequence[IssueRecord] | None = None,
    ) -> TriageOutcome:
        if self._gateway is None:
            raise RuntimeError("A GitHub IssueGateway is required for triage_single_issue.")
        effective_dry_run = self._config.comments.dry_run if dry_run is None else dry_run
        target = self._gateway.get_issue(issue_number)

        skip_reason = self.check_target_exclusion(target)
        if skip_reason:
            return TriageOutcome(
                target_issue=target,
                matches=(),
                action="skipped",
                dry_run=effective_dry_run,
                skipped_reason=skip_reason,
            )

        active_corpus = corpus if corpus is not None else self._load_corpus()
        matches = self.evaluate_issue(target, active_corpus)
        return self._reconcile_issue(target, matches, dry_run=effective_dry_run)

    def scan_open_issues(
        self,
        *,
        max_issues: int = 50,
        dry_run: bool | None = None,
    ) -> tuple[TriageOutcome, ...]:
        if self._gateway is None:
            raise RuntimeError("A GitHub IssueGateway is required for scan_open_issues.")
        effective_dry_run = self._config.comments.dry_run if dry_run is None else dry_run
        corpus = self._load_corpus()
        open_targets = sorted(
            (item for item in corpus if item.state == "open" and not item.is_pull_request),
            key=lambda item: item.number,
            reverse=True,
        )[: max(1, max_issues)]

        outcomes: list[TriageOutcome] = []
        write_actions = 0

        for target in open_targets:
            skip_reason = self.check_target_exclusion(target)
            if skip_reason:
                outcomes.append(
                    TriageOutcome(
                        target_issue=target,
                        matches=(),
                        action="skipped",
                        dry_run=effective_dry_run,
                        skipped_reason=skip_reason,
                    )
                )
                continue

            matches = self.evaluate_issue(target, corpus)
            force_dry_for_budget = (
                not effective_dry_run
                and bool(matches)
                and write_actions >= self._config.comments.max_comments_per_run
            )
            outcome = self._reconcile_issue(
                target,
                matches,
                dry_run=(effective_dry_run or force_dry_for_budget),
            )
            if outcome.comment_created or outcome.comment_updated:
                write_actions += 1
                time.sleep(0.35)
            outcomes.append(outcome)

        return tuple(outcomes)

    def audit_historical_issues(
        self,
        *,
        max_issues: int = 100,
        corpus: Sequence[IssueRecord] | None = None,
    ) -> AuditSummary:
        active_corpus = corpus if corpus is not None else self._load_corpus()
        repo_name = self._gateway.repository if self._gateway is not None else "local/corpus"

        sorted_issues = sorted(
            (item for item in active_corpus if not item.is_pull_request),
            key=lambda item: item.number,
            reverse=True,
        )[: max(1, max_issues)]

        outcomes: list[TriageOutcome] = []
        matched_count = 0
        known_duplicate_count = 0
        known_duplicate_hits = 0
        non_duplicate_flagged = 0
        dup_label_norm = self._config.comments.duplicate_label.casefold()

        for item in sorted_issues:
            is_known_dup = (
                item.state_reason == "duplicate"
                or "duplicate" in item.labels
                or dup_label_norm in item.labels
            )
            if is_known_dup:
                known_duplicate_count += 1

            matches = self.evaluate_issue(item, active_corpus)
            preview = render_duplicate_comment(matches, self._config.comments) if matches else ""
            outcome = TriageOutcome(
                target_issue=item,
                matches=matches,
                action="would_flag" if matches else "clean",
                dry_run=True,
                comment_preview=preview,
            )
            outcomes.append(outcome)
            if matches:
                matched_count += 1
                if is_known_dup:
                    known_duplicate_hits += 1
                else:
                    non_duplicate_flagged += 1

        return AuditSummary(
            repository=repo_name,
            evaluated_count=len(outcomes),
            matched_count=matched_count,
            known_duplicate_count=known_duplicate_count,
            known_duplicate_hits=known_duplicate_hits,
            non_duplicate_flagged=non_duplicate_flagged,
            outcomes=tuple(outcomes),
        )


def format_outcomes_markdown(
    title: str,
    outcomes: Sequence[TriageOutcome],
    *,
    repository: str = "",
) -> str:
    flagged = [item for item in outcomes if item.matches]
    lines = [
        f"## {title}",
        "",
        f"- **Repository:** `{repository or 'local'}`",
        f"- **Issues evaluated:** {len(outcomes)}",
        f"- **Possible duplicates identified:** {len(flagged)}",
    ]
    if flagged:
        lines.extend(
            [
                "",
                "| Issue | Top matches | Lead confidence | Evidence | Mode |",
                "|---|---|---:|---|---|",
            ]
        )
        for item in flagged[:50]:
            refs = ", ".join(f"#{m.issue.number}" for m in item.matches)
            lead = item.matches[0]
            mode_label = "dry-run" if item.dry_run else item.action
            lines.append(
                f"| #{item.target_issue.number} | {refs} | {lead.confidence:.2f} | "
                f"{lead.primary_reason} | {mode_label} |"
            )
    else:
        lines.extend(["", "No issues exceeded the duplicate confidence threshold."])
    return "\n".join(lines) + "\n"


def write_evaluation_reports(
    report_dir: Path,
    outcomes: Sequence[TriageOutcome],
    *,
    repository: str,
    title: str = "DupliX Triage Summary",
) -> tuple[Path, Path]:
    report_dir.mkdir(parents=True, exist_ok=True)
    md_path = report_dir / "summary.md"
    json_path = report_dir / "report.json"

    markdown = format_outcomes_markdown(title, outcomes, repository=repository)
    md_path.write_text(redact_sensitive_text(markdown), encoding="utf-8")

    serializable: list[dict[str, Any]] = []
    for item in outcomes:
        serializable.append(
            {
                "issue_number": item.target_issue.number,
                "state": item.target_issue.state,
                "action": item.action,
                "dry_run": item.dry_run,
                "skipped_reason": item.skipped_reason,
                "label_applied": item.label_applied,
                "label_removed": item.label_removed,
                "comment_created": item.comment_created,
                "comment_updated": item.comment_updated,
                "matches": [
                    {
                        "issue_number": m.issue.number,
                        "state": m.issue.state,
                        "confidence": m.confidence,
                        "primary_reason": m.primary_reason,
                        "lexical_score": m.lexical_score,
                        "concept_score": m.concept_score,
                        "diagnostic_score": m.diagnostic_score,
                        "divergence_penalty": m.divergence_penalty,
                    }
                    for m in item.matches
                ],
            }
        )

    json_payload = {
        "repository": repository,
        "evaluated_count": len(outcomes),
        "matched_count": sum(1 for item in outcomes if item.matches),
        "outcomes": serializable,
    }
    json_path.write_text(
        redact_sensitive_text(json.dumps(json_payload, indent=2)),
        encoding="utf-8",
    )
    return md_path, json_path
