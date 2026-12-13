"""Issue template stripping, fence extraction, and document preparation."""

from __future__ import annotations

import re

from duplix.config import DuplixConfig
from duplix.diagnostics import extract_diagnostics
from duplix.models import IssueRecord, PreparedIssue
from duplix.multilingual import build_char_ngrams, extract_concepts, fold_diacritics, tokenize_multilingual
from duplix.security import clamp_untrusted_text, redact_sensitive_text

HEADING_LINE_RE = re.compile(r"^\s{0,3}#{1,6}\s+(.+?)\s*#*\s*$")
FENCE_OPEN_RE = re.compile(r"^\s*(`{3,}|~{3,})([^\n]*)$")
TITLE_TAG_PREFIX_RE = re.compile(r"^\s*(?:\[[^\]\n]{1,32}\]\s*:?\s*)+")
CRASH_TITLE_BOILERPLATE_RE = re.compile(
    r"(?i)^\[?\s*crash\s*\]?\s*[A-Za-z0-9_$.]+\s+on\s+android\s+\d+(?:\.\d+)?\s*[-–—]\s*\S+.*$"
)
CHECKBOX_ITEM_RE = re.compile(r"^\s*[-*+]\s*\[[ xX]\]\s+.*$")
EMPTY_NUMBERED_STEP_RE = re.compile(r"^\s*\d+\.\s*(?:\.{2,})?\s*$")
HTML_COMMENT_RE = re.compile(r"<!--.*?-->", re.DOTALL)
HTML_TAG_RE = re.compile(r"<[^>]{1,400}>")
MARKDOWN_IMAGE_RE = re.compile(r"!\[[^\]\n]{0,200}\]\([^)\n]{0,600}\)")
MARKDOWN_LINK_RE = re.compile(r"\[([^\]\n]{1,200})\]\([^)\n]{0,600}\)")
RAW_URL_RE = re.compile(r"\b(?:https?://|www\.)\S+", re.IGNORECASE)
KV_DIAGNOSTIC_LINE_RE = re.compile(
    r"^\s*(?:app|state|playing|mode|track_id|title|artist|source|position_ms|buffered_ms|"
    r"duration_ms|speed|audio_session|audio_offload_\w+|audio_output_path|error_code|"
    r"audio|video|cache_bytes|transport|validated|metered|active_strategy|client(?:_\w+)?|"
    r"policy_\w+|REEL_\w+|DIRECT|PERSISTED|SEARCH|STANDARD|status|process_uptime|"
    r"configuration|previous_process_exit|Crash time \(UTC\)|Source|Last screen|Skin|"
    r"R8 map id|Thread|Timeout|TimeoutStart|Rss\w+|VmSwapKb|BaseFsVerity|capacity|"
    r"timestamp_ms|window_ms|ABI|Build type|Build fingerprint|Cmd line|Debug Store)\s*[:=]"
)
RECENT_ACTIVITY_LINE_RE = re.compile(r"^\s*-\d+[hms](?:\d+[ms])?\s+(?:activity|app|screen|skin)\b", re.I)
WHITESPACE_RE = re.compile(r"\s+")

NO_RESPONSE_MARKERS: frozenset[str] = frozenset(
    {
        "_no response_",
        "no response",
        "n/a",
        "na",
        "none",
        "none recorded",
        "unavailable",
        "-",
        "not applicable",
        "nessuna risposta",
        "sin respuesta",
    }
)


def _normalize_heading(raw_heading: str) -> str:
    folded = fold_diacritics(raw_heading).strip(" *_:?!")
    return WHITESPACE_RE.sub(" ", folded).casefold()


def _detect_platform(section_text: str, title: str) -> str:
    combined = f"{title}\n{section_text}".casefold()
    has_android = "android" in combined
    has_windows = "windows" in combined
    has_linux = "linux" in combined
    if "shared infrastructure" in combined or "not platform-specific" in combined or "not sure" in combined:
        return "shared"
    if has_android and (has_windows or has_linux):
        return "multi"
    if has_windows:
        return "windows"
    if has_linux:
        return "linux"
    if has_android:
        return "android"
    return "unknown"


def _split_fenced_blocks(text: str) -> tuple[list[str], list[str]]:
    prose_lines: list[str] = []
    code_blocks: list[str] = []
    active_fence_char = ""
    active_fence_len = 0
    current_block: list[str] = []

    for line in text.splitlines():
        if not active_fence_char:
            open_match = FENCE_OPEN_RE.match(line)
            if open_match:
                marker = open_match.group(1)
                active_fence_char = marker[0]
                active_fence_len = len(marker)
                current_block = []
                continue
            prose_lines.append(line)
        else:
            stripped = line.strip()
            if len(stripped) >= active_fence_len and all(ch == active_fence_char for ch in stripped):
                if current_block:
                    code_blocks.append("\n".join(current_block))
                active_fence_char = ""
                active_fence_len = 0
                current_block = []
            else:
                current_block.append(line)

    if current_block:
        code_blocks.append("\n".join(current_block))

    return prose_lines, code_blocks


def split_markdown_sections(body: str) -> list[tuple[str | None, str]]:
    sections: list[tuple[str | None, list[str]]] = [(None, [])]
    active_fence_char = ""
    active_fence_len = 0

    for line in body.splitlines():
        if not active_fence_char:
            open_match = FENCE_OPEN_RE.match(line)
            if open_match:
                marker = open_match.group(1)
                active_fence_char = marker[0]
                active_fence_len = len(marker)
                sections[-1][1].append(line)
                continue
            heading_match = HEADING_LINE_RE.match(line)
            if heading_match:
                sections.append((_normalize_heading(heading_match.group(1)), []))
                continue
            sections[-1][1].append(line)
        else:
            sections[-1][1].append(line)
            stripped = line.strip()
            if len(stripped) >= active_fence_len and all(ch == active_fence_char for ch in stripped):
                active_fence_char = ""
                active_fence_len = 0

    return [(heading, "\n".join(lines)) for heading, lines in sections]


def _is_boilerplate_line(line: str, boilerplate_phrases: tuple[str, ...]) -> bool:
    stripped = line.strip()
    if not stripped:
        return True
    if CHECKBOX_ITEM_RE.match(stripped) or EMPTY_NUMBERED_STEP_RE.match(stripped):
        return True
    if KV_DIAGNOSTIC_LINE_RE.match(stripped) or RECENT_ACTIVITY_LINE_RE.match(stripped):
        return True
    lower = stripped.strip("*_ ").casefold()
    if lower in NO_RESPONSE_MARKERS:
        return True
    if lower in {
        "recent activity:",
        "runtime:",
        "recent playback errors:",
        "the application terminated unexpectedly.",
        "[playback]",
        "[formats]",
        "[network]",
        "[resolver]",
    }:
        return True
    if re.search(r"(?i)\bclosed unexpectedly because of an uncaught [A-Za-z0-9_$.]+\.?$", lower):
        return True
    return any(phrase in lower for phrase in boilerplate_phrases)


def _clean_prose_lines(lines: list[str], boilerplate_phrases: tuple[str, ...]) -> str:
    kept: list[str] = []
    for raw_line in lines:
        line = HTML_COMMENT_RE.sub(" ", raw_line)
        line = MARKDOWN_IMAGE_RE.sub(" ", line)
        line = MARKDOWN_LINK_RE.sub(r"\1", line)
        line = HTML_TAG_RE.sub(" ", line)
        line = RAW_URL_RE.sub(" ", line)
        if _is_boilerplate_line(line, boilerplate_phrases):
            continue
        kept.append(line)
    joined = " ".join(kept)
    return WHITESPACE_RE.sub(" ", joined).strip()


def normalize_title(raw_title: str) -> str:
    if CRASH_TITLE_BOILERPLATE_RE.match(raw_title.strip()):
        return ""
    stripped = TITLE_TAG_PREFIX_RE.sub("", raw_title)
    stripped = RAW_URL_RE.sub(" ", stripped)
    stripped = re.sub(r"\bv?\d+\.\d+(?:\.\d+)*(?:-[A-Za-z0-9._-]+)?\b", " ", stripped)
    return WHITESPACE_RE.sub(" ", stripped).strip()


FEATURE_LABELS = frozenset({"feature request", "enhancement"})
BUG_LABELS = frozenset({"bug"})
ISSUE_KIND_LABELS = FEATURE_LABELS | BUG_LABELS


def _detect_issue_kind(issue: IssueRecord, sections: list[tuple[str | None, str]]) -> str:
    labels = {label.casefold().strip() for label in issue.labels}
    headings = {heading for heading, _ in sections if heading is not None}
    feature = bool(labels & FEATURE_LABELS) or {
        "problem or use case", "proposed solution"
    }.issubset(headings)
    bug = bool(labels & BUG_LABELS) or (
        "problem description" in headings
        and ("steps to reproduce" in headings or {"actual behavior", "expected behavior"}.issubset(headings))
    )
    if feature and bug:
        return "ambiguous"
    if feature:
        return "feature"
    if bug:
        return "bug"
    return "unknown"


def prepare_issue(issue: IssueRecord, config: DuplixConfig) -> PreparedIssue:
    safe_title = redact_sensitive_text(clamp_untrusted_text(issue.title, config.security.max_title_chars))
    safe_body = redact_sensitive_text(clamp_untrusted_text(issue.body, config.security.max_body_chars))

    sections = split_markdown_sections(safe_body)
    platform_section_text = ""
    area_text = ""
    prose_chunks: list[str] = []
    diagnostic_chunks: list[str] = []

    for heading, content in sections:
        if heading == "platform":
            platform_section_text = content
            continue
        if heading == "affected area":
            area_text = WHITESPACE_RE.sub(" ", content).strip().casefold()[:80]
            continue
        if heading is not None and heading in config.templates.ignored_sections:
            continue
        if heading is not None and any(
            heading.startswith(prefix) for prefix in config.templates.log_section_prefixes
        ):
            diagnostic_chunks.append(content)
            continue

        prose_lines, fenced_blocks = _split_fenced_blocks(content)
        if fenced_blocks:
            diagnostic_chunks.extend(fenced_blocks)
        diagnostic_inline = [
            ln for ln in prose_lines if KV_DIAGNOSTIC_LINE_RE.match(ln) or "\tat " in ln or "Caused by:" in ln
        ]
        if diagnostic_inline:
            diagnostic_chunks.append("\n".join(diagnostic_inline))

        cleaned_prose = _clean_prose_lines(prose_lines, config.templates.boilerplate_phrases)
        if cleaned_prose:
            prose_chunks.append(cleaned_prose)

    clean_title = normalize_title(safe_title)
    clean_prose = " ".join(prose_chunks).strip()
    diagnostic_blob = "\n".join(diagnostic_chunks)

    diagnostics = extract_diagnostics(
        title=safe_title,
        diagnostic_text=diagnostic_blob,
        prose_text=clean_prose,
        app_package_prefixes=config.templates.app_package_prefixes,
    )

    platform = _detect_platform(platform_section_text, safe_title)
    title_tokens = tokenize_multilingual(clean_title)
    body_tokens = tokenize_multilingual(clean_prose)

    combined_human_text = f"{clean_title} {clean_prose}".strip()
    concepts = extract_concepts(
        combined_human_text,
        raw_tokens=(*title_tokens, *body_tokens),
        custom_synonyms=config.templates.custom_synonyms,
    )
    char_grams = build_char_ngrams((*title_tokens, *body_tokens[:120]))

    distinct_terms = set(title_tokens) | set(body_tokens) | set(concepts)
    diag_signal_terms = (
        len(diagnostics.culprit_frames) * 3
        + len(diagnostics.normalized_messages) * 3
        + len(diagnostics.boundary_frames) * 2
        + len(diagnostics.error_codes) * 2
    )
    meaningful_count = len(distinct_terms) + diag_signal_terms

    return PreparedIssue(
        record=issue,
        clean_title=clean_title,
        clean_prose=clean_prose,
        platform=platform,
        area=area_text,
        title_tokens=title_tokens,
        body_tokens=body_tokens,
        concept_tokens=concepts,
        char_grams=char_grams,
        diagnostics=diagnostics,
        meaningful_term_count=meaningful_count,
        issue_kind=_detect_issue_kind(issue, sections),
    )
