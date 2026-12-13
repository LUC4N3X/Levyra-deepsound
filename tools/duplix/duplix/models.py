"""Core immutable data models for DupliX."""

from __future__ import annotations

from dataclasses import dataclass, field
from datetime import datetime


@dataclass(frozen=True)
class IssueRecord:
    issue_id: int
    number: int
    title: str
    body: str
    state: str
    state_reason: str | None = None
    labels: frozenset[str] = field(default_factory=frozenset)
    author_login: str = ""
    author_type: str = "User"
    created_at: datetime | None = None
    updated_at: datetime | None = None
    closed_at: datetime | None = None
    is_pull_request: bool = False


@dataclass(frozen=True)
class IssueComment:
    comment_id: int
    body: str
    author_login: str
    author_type: str = "User"


@dataclass(frozen=True)
class DiagnosticProfile:
    failure_kind: str = "none"
    exception_types: tuple[str, ...] = ()
    root_exception: str = ""
    is_generic_exception: bool = False
    normalized_messages: tuple[str, ...] = ()
    culprit_frames: tuple[str, ...] = ()
    boundary_frames: tuple[str, ...] = ()
    external_modules: tuple[str, ...] = ()
    error_codes: tuple[str, ...] = ()
    anr_subject: str = ""
    crash_thread: str = ""
    r8_map_id: str = ""
    is_truncated_dump: bool = False

    @property
    def has_structured_signal(self) -> bool:
        return bool(
            self.exception_types
            or self.culprit_frames
            or self.boundary_frames
            or self.error_codes
            or self.anr_subject
        )

    @property
    def has_specific_culprit(self) -> bool:
        return bool(
            self.culprit_frames or self.boundary_frames or self.normalized_messages or self.error_codes
        )


@dataclass(frozen=True)
class PreparedIssue:
    record: IssueRecord
    clean_title: str
    clean_prose: str
    platform: str
    area: str
    title_tokens: tuple[str, ...]
    body_tokens: tuple[str, ...]
    concept_tokens: tuple[str, ...]
    char_grams: tuple[str, ...]
    diagnostics: DiagnosticProfile
    meaningful_term_count: int
    issue_kind: str = "unknown"


@dataclass(frozen=True)
class EvidenceItem:
    channel: str
    score: float
    summary: str


@dataclass(frozen=True)
class DuplicateCandidate:
    issue: IssueRecord
    confidence: float
    evidence: tuple[EvidenceItem, ...]
    primary_reason: str
    lexical_score: float = 0.0
    concept_score: float = 0.0
    diagnostic_score: float = 0.0
    divergence_penalty: float = 0.0


@dataclass(frozen=True)
class TriageOutcome:
    target_issue: IssueRecord
    matches: tuple[DuplicateCandidate, ...]
    action: str
    dry_run: bool
    label_applied: bool = False
    label_removed: bool = False
    comment_created: bool = False
    comment_updated: bool = False
    skipped_reason: str = ""
    comment_preview: str = ""


@dataclass(frozen=True)
class AuditSummary:
    repository: str
    evaluated_count: int
    matched_count: int
    known_duplicate_count: int
    known_duplicate_hits: int
    non_duplicate_flagged: int
    outcomes: tuple[TriageOutcome, ...]

    @property
    def match_rate(self) -> float:
        return self.matched_count / self.evaluated_count if self.evaluated_count else 0.0
