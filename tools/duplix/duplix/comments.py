"""Natural, concise, idempotent English comment formatting and digest parsing."""

from __future__ import annotations

import hashlib
import re
from collections.abc import Sequence

from duplix.config import CommentConfig
from duplix.models import DuplicateCandidate
from duplix.security import sanitize_inline_display_text

COMMENT_MARKER = "<!-- duplix:v1 -->"
DIGEST_MARKER_RE = re.compile(r"<!--\s*duplix-digest:([0-9a-f]{16})\s*-->")


def _issue_state_tag(candidate: DuplicateCandidate) -> str:
    if candidate.issue.state != "open":
        if "resolved" in candidate.issue.labels or candidate.issue.state_reason == "completed":
            return "resolved"
        return "closed"
    return "open"


def compute_matches_digest(
    matches: Sequence[DuplicateCandidate],
    comment_config: CommentConfig,
) -> str:
    if not matches:
        payload = f"retracted|{comment_config.retracted_text}"
    else:
        entries = [
            f"{m.issue.number}:{_issue_state_tag(m)}:{m.primary_reason}:{int(comment_config.include_candidate_titles)}"
            for m in matches
        ]
        payload = "|".join(entries)
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()[:16]


def extract_comment_digest(body: str) -> str | None:
    if COMMENT_MARKER not in body:
        return None
    match = DIGEST_MARKER_RE.search(body)
    return match.group(1) if match else ""


def render_duplicate_comment(
    matches: Sequence[DuplicateCandidate],
    comment_config: CommentConfig,
) -> str:
    digest = compute_matches_digest(matches, comment_config)
    lines = [
        COMMENT_MARKER,
        f"<!-- duplix-digest:{digest} -->",
    ]

    if not matches:
        lines.append(comment_config.retracted_text)
        return "\n".join(lines)

    lines.append(comment_config.header_text)
    lines.append("")

    for item in matches[:3]:
        state_tag = _issue_state_tag(item)
        detail = f"{state_tag}, {item.primary_reason}" if item.primary_reason else state_tag
        if comment_config.include_candidate_titles:
            safe_title = sanitize_inline_display_text(item.issue.title, max_chars=80)
            if safe_title:
                lines.append(f"- #{item.issue.number}: {safe_title} ({detail})")
                continue
        lines.append(f"- #{item.issue.number} ({detail})")

    if comment_config.footer_text:
        lines.append("")
        lines.append(comment_config.footer_text)

    return "\n".join(lines)
