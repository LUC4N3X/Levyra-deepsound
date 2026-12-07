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
    return _body_digest(_render_comment_body(matches, comment_config))


def _body_digest(body: str) -> str:
    return hashlib.sha256(body.encode("utf-8")).hexdigest()[:16]


def extract_comment_digest(body: str) -> str | None:
    if COMMENT_MARKER not in body:
        return None
    match = DIGEST_MARKER_RE.search(body)
    return match.group(1) if match else ""


def render_duplicate_comment(
    matches: Sequence[DuplicateCandidate],
    comment_config: CommentConfig,
) -> str:
    body = _render_comment_body(matches, comment_config)
    return f"{COMMENT_MARKER}\n<!-- duplix-digest:{_body_digest(body)} -->\n{body}"


def _render_comment_body(
    matches: Sequence[DuplicateCandidate],
    comment_config: CommentConfig,
) -> str:
    if not matches:
        return comment_config.retracted_text

    lines = [comment_config.header_text, ""]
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


def _visible_comment_body(comment: str) -> str:
    marker, _, body = comment.partition("\n")
    if marker != COMMENT_MARKER:
        return comment
    digest, _, content = body.partition("\n")
    return content if DIGEST_MARKER_RE.fullmatch(digest) else body


def comment_body_changed(existing: str, desired: str) -> bool:
    return _visible_comment_body(existing) != _visible_comment_body(desired)
