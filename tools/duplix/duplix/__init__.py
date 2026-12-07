"""DupliX: zero-API, crash-aware and multilingual GitHub duplicate issue detector."""

from __future__ import annotations

from duplix.config import DuplixConfig, load_config
from duplix.engine import DuplixEngine
from duplix.models import (
    AuditSummary,
    DiagnosticProfile,
    DuplicateCandidate,
    EvidenceItem,
    IssueComment,
    IssueRecord,
    TriageOutcome,
)

__version__ = "1.0.0"

__all__ = [
    "AuditSummary",
    "DiagnosticProfile",
    "DuplixConfig",
    "DuplixEngine",
    "DuplicateCandidate",
    "EvidenceItem",
    "IssueComment",
    "IssueRecord",
    "TriageOutcome",
    "__version__",
    "load_config",
]
