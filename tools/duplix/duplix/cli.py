"""Command-line and GitHub Actions entrypoint for DupliX."""

from __future__ import annotations

import argparse
import json
import logging
import os
from collections.abc import Sequence
from pathlib import Path

from duplix.cache import DuplixCache
from duplix.config import DuplixConfig, DuplixConfigError, load_config
from duplix.engine import DuplixEngine, format_outcomes_markdown, write_evaluation_reports
from duplix.github_api import DuplixApiError, DuplixRateLimitError, GitHubRestClient
from duplix.models import TriageOutcome
from duplix.normalizer import ISSUE_KIND_LABELS
from duplix.security import DuplixSecurityError, redact_sensitive_text, validate_repository


def _resolve_default_config_path() -> Path | None:
    candidate = Path(".github/duplix.toml")
    return candidate if candidate.is_file() else None


def _parse_bool_flag(raw: str) -> bool:
    norm = raw.strip().casefold()
    if norm in {"1", "true", "yes"}:
        return True
    if norm in {"0", "false", "no", ""}:
        return False
    raise DuplixConfigError(f"Expected boolean flag, got {raw!r}.")


def _parse_bounded_int(raw: str, field_name: str, *, minimum: int = 1, maximum: int = 5000) -> int:
    cleaned = raw.strip()
    if not cleaned.isdigit():
        raise DuplixConfigError(f"{field_name} must be a positive integer.")
    value = int(cleaned)
    if not (minimum <= value <= maximum):
        raise DuplixConfigError(f"{field_name} must be between {minimum} and {maximum}.")
    return value


def _write_github_outputs(outcomes: Sequence[TriageOutcome]) -> None:
    output_file = os.environ.get("GITHUB_OUTPUT", "").strip()
    if not output_file:
        return
    matched = sum(1 for item in outcomes if item.matches)
    comment_actions = sum(1 for item in outcomes if item.comment_created or item.comment_updated)
    lines = [
        f"evaluated_count={len(outcomes)}",
        f"matched_count={matched}",
        f"comment_actions={comment_actions}",
    ]
    with Path(output_file).open("a", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + "\n")


def _append_step_summary(markdown: str) -> None:
    summary_file = os.environ.get("GITHUB_STEP_SUMMARY", "").strip()
    if not summary_file:
        return
    with Path(summary_file).open("a", encoding="utf-8") as handle:
        handle.write(redact_sensitive_text(markdown) + "\n")


def _event_issue_number_and_should_run(event_path: str) -> tuple[int | None, str]:
    if not event_path or not Path(event_path).is_file():
        return None, "missing_event_payload"
    try:
        payload = json.loads(Path(event_path).read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return None, "invalid_event_payload"

    if not isinstance(payload, dict):
        return None, "invalid_event_payload"

    issue_obj = payload.get("issue")
    if not isinstance(issue_obj, dict):
        return None, "not_issue_event"
    if "pull_request" in issue_obj:
        return None, "pull_request_event"

    number = issue_obj.get("number")
    if not isinstance(number, int) or number <= 0:
        return None, "invalid_issue_number"

    action = str(payload.get("action", "")).casefold()
    if action == "edited":
        changes = payload.get("changes")
        if not isinstance(changes, dict) or ("title" not in changes and "body" not in changes):
            return number, "metadata_only_edit"
    elif action in {"labeled", "unlabeled"}:
        label = payload.get("label")
        name = label.get("name") if isinstance(label, dict) else None
        if not isinstance(name, str) or name.strip().casefold() not in ISSUE_KIND_LABELS:
            return number, "unrelated_label_change"

    return number, ""


def _build_engine_and_cache(
    repository: str,
    config: DuplixConfig,
    cache_dir_raw: str,
) -> tuple[DuplixEngine, DuplixCache]:
    validated_repo = validate_repository(repository)
    cache_dir = Path(cache_dir_raw) if cache_dir_raw.strip() else None
    cache = DuplixCache(validated_repo, config.cache, directory=cache_dir)
    credential = os.environ.get("GITHUB_TOKEN", "") or os.environ.get("GH_TOKEN", "")
    api_url = os.environ.get("GITHUB_API_URL", "https://api.github.com")
    client = GitHubRestClient(
        validated_repo,
        credential,
        config,
        api_base_url=api_url,
        cache=cache,
    )
    return DuplixEngine(config, client), cache


def _run_mode(
    *,
    mode: str,
    repository: str,
    config: DuplixConfig,
    issue_number: int | None,
    dry_run: bool | None,
    max_issues: int,
    cache_dir: str,
    report_dir: str,
) -> int:
    engine, cache = _build_engine_and_cache(repository, config, cache_dir)
    outcomes: tuple[TriageOutcome, ...] = ()
    summary_title = "DupliX Triage Summary"

    try:
        if mode == "event":
            event_path = os.environ.get("GITHUB_EVENT_PATH", "").strip()
            ev_number, skip_reason = _event_issue_number_and_should_run(event_path)
            if skip_reason or ev_number is None:
                logging.info("Skipping event (%s).", skip_reason or "no_issue")
                _write_github_outputs(())
                return 0
            outcome = engine.triage_single_issue(ev_number, dry_run=dry_run)
            outcomes = (outcome,)
        elif mode == "single":
            if issue_number is None or issue_number <= 0:
                raise DuplixConfigError("An issue number is required when mode is 'single'.")
            outcome = engine.triage_single_issue(issue_number, dry_run=dry_run)
            outcomes = (outcome,)
        elif mode == "open":
            outcomes = engine.scan_open_issues(max_issues=max_issues, dry_run=dry_run)
            summary_title = "DupliX Open Issues Scan"
        elif mode == "audit":
            audit = engine.audit_historical_issues(max_issues=max_issues)
            outcomes = audit.outcomes
            summary_title = (
                f"DupliX Historical Dry-Run Audit ({audit.matched_count}/{audit.evaluated_count} flagged)"
            )
        else:
            raise DuplixConfigError(f"Unsupported execution mode: {mode!r}")
    finally:
        cache.save()

    _write_github_outputs(outcomes)
    markdown = format_outcomes_markdown(summary_title, outcomes, repository=repository)
    _append_step_summary(markdown)

    if report_dir.strip():
        md_file, json_file = write_evaluation_reports(
            Path(report_dir.strip()),
            outcomes,
            repository=repository,
            title=summary_title,
        )
        logging.info("Wrote evaluation reports to %s and %s.", md_file, json_file)
    else:
        for item in outcomes:
            if item.matches:
                refs = ", ".join(
                    f"#{m.issue.number} ({m.confidence:.2f}, {m.primary_reason})" for m in item.matches
                )
                logging.info(
                    "Issue #%d [%s]: %s",
                    item.target_issue.number,
                    "dry-run" if item.dry_run else item.action,
                    refs,
                )
            elif item.skipped_reason:
                logging.info("Issue #%d skipped (%s).", item.target_issue.number, item.skipped_reason)
            else:
                logging.info(
                    "Issue #%d: no duplicate above threshold (%s).", item.target_issue.number, item.action
                )

    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="duplix",
        description="Autonomous, zero-API, crash-aware and multilingual GitHub duplicate issue detector.",
    )
    parser.add_argument(
        "--config",
        help="Path to .github/duplix.toml or JSON config file.",
    )
    sub = parser.add_subparsers(dest="command", required=True)

    check_p = sub.add_parser("check", help="Evaluate a single issue.")
    check_p.add_argument("--repo", required=True, help="Repository in owner/name format.")
    check_p.add_argument("--issue", type=int, required=True, help="Target issue number.")
    check_p.add_argument("--dry-run", action="store_true", help="Do not modify labels or comments.")
    check_p.add_argument("--cache-dir", default="", help="Optional cache directory.")
    check_p.add_argument("--report-dir", default="", help="Optional report output directory.")

    scan_p = sub.add_parser("scan", help="Evaluate open issues in bulk.")
    scan_p.add_argument("--repo", required=True, help="Repository in owner/name format.")
    scan_p.add_argument("--max-issues", type=int, default=50, help="Maximum open issues to inspect.")
    scan_p.add_argument("--dry-run", action="store_true", help="Do not modify labels or comments.")
    scan_p.add_argument("--cache-dir", default="", help="Optional cache directory.")
    scan_p.add_argument("--report-dir", default="", help="Optional report output directory.")

    audit_p = sub.add_parser("audit", help="Run a historical dry-run accuracy audit.")
    audit_p.add_argument("--repo", required=True, help="Repository in owner/name format.")
    audit_p.add_argument("--max-issues", type=int, default=100, help="Historical issues to backtest.")
    audit_p.add_argument("--cache-dir", default="", help="Optional cache directory.")
    audit_p.add_argument("--report-dir", default="", help="Optional report output directory.")

    event_p = sub.add_parser("github-event", help="Process GITHUB_EVENT_PATH inside GitHub Actions.")
    event_p.add_argument("--repo", default="", help="Repository slug (defaults to GITHUB_REPOSITORY).")
    event_p.add_argument("--dry-run", action="store_true", help="Force dry-run mode.")
    event_p.add_argument("--cache-dir", default="", help="Optional cache directory.")
    event_p.add_argument("--report-dir", default="", help="Optional report output directory.")

    sub.add_parser("action-entry", help="Internal composite GitHub Action entrypoint.")
    return parser


def main(argv: Sequence[str] | None = None) -> int:
    logging.basicConfig(level=logging.INFO, format="%(levelname)s: %(message)s")
    parser = build_parser()
    args = parser.parse_args(argv)

    try:
        if args.command == "action-entry":
            cfg_env = os.environ.get("DUPLIX_CONFIG_PATH", "").strip()
            cfg_path: Path | None = (
                Path(cfg_env) if cfg_env and Path(cfg_env).is_file() else _resolve_default_config_path()
            )
            config = load_config(cfg_path)

            mode = os.environ.get("DUPLIX_ACTION_MODE", "event").strip().casefold() or "event"
            repo = os.environ.get("DUPLIX_REPO", "") or os.environ.get("GITHUB_REPOSITORY", "")
            raw_issue = os.environ.get("DUPLIX_ISSUE_NUMBER", "").strip()
            issue_num = (
                _parse_bounded_int(raw_issue, "issue-number", maximum=10_000_000) if raw_issue else None
            )

            raw_dry = os.environ.get("DUPLIX_DRY_RUN_INPUT", "").strip()
            dry_override = _parse_bool_flag(raw_dry) if raw_dry else None

            raw_max = os.environ.get("DUPLIX_MAX_ISSUES_INPUT", "50").strip() or "50"
            max_issues = _parse_bounded_int(raw_max, "max-issues", minimum=1, maximum=1000)

            return _run_mode(
                mode=mode,
                repository=repo,
                config=config,
                issue_number=issue_num,
                dry_run=dry_override,
                max_issues=max_issues,
                cache_dir=os.environ.get("DUPLIX_CACHE_DIR_INPUT", ""),
                report_dir=os.environ.get("DUPLIX_REPORT_DIR_INPUT", ""),
            )

        cfg_path = Path(args.config) if args.config else _resolve_default_config_path()
        config = load_config(cfg_path)

        if args.command == "check":
            return _run_mode(
                mode="single",
                repository=args.repo,
                config=config,
                issue_number=args.issue,
                dry_run=True if args.dry_run else None,
                max_issues=1,
                cache_dir=args.cache_dir,
                report_dir=args.report_dir,
            )
        if args.command == "scan":
            return _run_mode(
                mode="open",
                repository=args.repo,
                config=config,
                issue_number=None,
                dry_run=True if args.dry_run else None,
                max_issues=args.max_issues,
                cache_dir=args.cache_dir,
                report_dir=args.report_dir,
            )
        if args.command == "audit":
            return _run_mode(
                mode="audit",
                repository=args.repo,
                config=config,
                issue_number=None,
                dry_run=True,
                max_issues=args.max_issues,
                cache_dir=args.cache_dir,
                report_dir=args.report_dir,
            )
        if args.command == "github-event":
            repo = args.repo or os.environ.get("GITHUB_REPOSITORY", "")
            return _run_mode(
                mode="event",
                repository=repo,
                config=config,
                issue_number=None,
                dry_run=True if args.dry_run else None,
                max_issues=1,
                cache_dir=args.cache_dir,
                report_dir=args.report_dir,
            )
    except DuplixRateLimitError as exc:
        logging.warning("%s", redact_sensitive_text(str(exc)))
        return 0
    except (DuplixConfigError, DuplixSecurityError, DuplixApiError) as exc:
        logging.error("%s", redact_sensitive_text(str(exc)))
        return 1

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
