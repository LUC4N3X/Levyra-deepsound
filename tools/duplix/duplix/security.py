"""Input sanitization, secret redaction, and network trust-boundary checks."""

from __future__ import annotations

import ipaddress
import re
import unicodedata
from urllib.parse import urlparse

REPOSITORY_SLUG_RE = re.compile(r"^[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}$")
ANSI_ESCAPE_RE = re.compile(r"\x1b\[[0-9;]*[A-Za-z]")
INTERNAL_MARKER_RE = re.compile(r"<!--\s*duplix(?:-[a-z0-9-]+)?:.*?-->", re.IGNORECASE | re.DOTALL)
GITHUB_CREDENTIAL_RE = re.compile(r"\b(?:gh[pousr]|github_pat)_[A-Za-z0-9_]{16,255}\b")
BEARER_HEADER_RE = re.compile(
    r"(?i)\b(authorization\s*[:=]\s*(?:bearer|token)\s+|bearer\s+)([A-Za-z0-9._~+/=-]{8,})"
)
URL_USERINFO_RE = re.compile(r"(https?://)([^/\s:@]+:[^/\s@]+)@")
JWT_RE = re.compile(r"\beyJ[A-Za-z0-9_-]{10,}\.eyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}\b")
QUERY_SECRET_RE = re.compile(
    r"(?i)([?&](?:access_token|auth_token|api_key|client_secret|signature|sig|token)=)([^&\s#\"']+)"
)
INLINE_URL_RE = re.compile(r"\b(?:https?://|www\.)\S+", re.IGNORECASE)
INLINE_HTML_RE = re.compile(r"<[^>]{0,512}>")
INLINE_MENTION_RE = re.compile(r"(?<!\w)@[A-Za-z0-9_.-]+")
INLINE_ISSUE_REF_RE = re.compile(r"(?<!\w)#(\d+)")
INLINE_MARKDOWN_CTRL_RE = re.compile(r"[\[\]()*_`~>|\\]")
WHITESPACE_RE = re.compile(r"\s+")

CGNAT_NETWORK = ipaddress.ip_network("100.64.0.0/10")


class DuplixSecurityError(ValueError):
    """Raised when an input or endpoint violates a DupliX trust boundary."""


def validate_repository(repository: str) -> str:
    cleaned = repository.strip()
    if not REPOSITORY_SLUG_RE.fullmatch(cleaned):
        raise DuplixSecurityError(f"Invalid GitHub repository identifier: {repository!r}")
    owner, name = cleaned.split("/", 1)
    if owner in {".", ".."} or name in {".", ".."}:
        raise DuplixSecurityError(f"Invalid GitHub repository path segments: {repository!r}")
    return cleaned


def is_disallowed_ip(host: str) -> bool:
    stripped = host.strip("[]")
    try:
        addr = ipaddress.ip_address(stripped)
    except ValueError:
        return False
    if (
        addr.is_private
        or addr.is_loopback
        or addr.is_link_local
        or addr.is_multicast
        or addr.is_unspecified
        or addr.is_reserved
    ):
        return True
    return isinstance(addr, ipaddress.IPv4Address) and addr in CGNAT_NETWORK


def validate_api_url(url: str, allowed_hosts: frozenset[str]) -> str:
    parsed = urlparse(url.strip())
    if parsed.scheme != "https":
        raise DuplixSecurityError("GitHub API URL must use https.")
    if parsed.username or parsed.password:
        raise DuplixSecurityError("GitHub API URL must not embed credentials.")
    if parsed.port not in (None, 443):
        raise DuplixSecurityError("GitHub API URL must use standard HTTPS port 443.")
    hostname = (parsed.hostname or "").casefold()
    if not hostname:
        raise DuplixSecurityError("GitHub API URL is missing a hostname.")
    if is_disallowed_ip(hostname):
        raise DuplixSecurityError(f"GitHub API URL points to a non-public IP literal: {hostname}")
    normalized_allowlist = {item.casefold() for item in allowed_hosts}
    if hostname not in normalized_allowlist:
        raise DuplixSecurityError(f"Host {hostname!r} is not in allowed_api_hosts.")
    return url.strip().rstrip("/")


def strip_unsafe_characters(text: str) -> str:
    without_ansi = ANSI_ESCAPE_RE.sub(" ", text)
    chars: list[str] = []
    for ch in without_ansi:
        if ch in ("\n", "\t"):
            chars.append(ch)
            continue
        if ch == "\r":
            chars.append("\n")
            continue
        category = unicodedata.category(ch)
        if category in {"Cf", "Cc", "Cs", "Co"}:
            continue
        chars.append(ch)
    return "".join(chars)


def clamp_untrusted_text(text: str | None, max_chars: int) -> str:
    if not text or max_chars <= 0:
        return ""
    bounded = text[: max_chars * 2]
    sanitized = strip_unsafe_characters(bounded)
    sanitized = INTERNAL_MARKER_RE.sub(" ", sanitized)
    return sanitized[:max_chars]


def redact_sensitive_text(text: str) -> str:
    if not text:
        return ""
    redacted = GITHUB_CREDENTIAL_RE.sub("<redacted-credential>", text)
    redacted = BEARER_HEADER_RE.sub(r"\1<redacted-credential>", redacted)
    redacted = URL_USERINFO_RE.sub(r"\1<redacted-userinfo>@", redacted)
    redacted = JWT_RE.sub("<redacted-jwt>", redacted)
    redacted = QUERY_SECRET_RE.sub(r"\1<redacted>", redacted)
    return redacted


def sanitize_inline_display_text(text: str, max_chars: int = 90) -> str:
    cleaned = clamp_untrusted_text(text, max_chars * 3)
    cleaned = redact_sensitive_text(cleaned)
    cleaned = INLINE_URL_RE.sub("", cleaned)
    cleaned = INLINE_HTML_RE.sub(" ", cleaned)
    cleaned = INLINE_MENTION_RE.sub("", cleaned)
    cleaned = INLINE_ISSUE_REF_RE.sub(r"issue \1", cleaned)
    cleaned = INLINE_MARKDOWN_CTRL_RE.sub(" ", cleaned)
    cleaned = WHITESPACE_RE.sub(" ", cleaned).strip()
    if len(cleaned) > max_chars:
        return cleaned[: max_chars - 1].rstrip() + "…"
    return cleaned
