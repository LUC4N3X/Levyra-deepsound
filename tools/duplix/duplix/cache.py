"""Deterministic, integrity-checked JSON cache for GitHub ETags and issue snapshots."""

from __future__ import annotations

import hashlib
import json
import os
import tempfile
import time
from datetime import datetime
from pathlib import Path
from typing import Any

from duplix.config import CacheConfig
from duplix.models import IssueRecord
from duplix.security import redact_sensitive_text, validate_repository

CACHE_SCHEMA_VERSION = 2


def default_cache_directory(repository: str) -> Path:
    safe_slug = validate_repository(repository).replace("/", "__")
    runner_temp = os.environ.get("RUNNER_TEMP", "").strip()
    cache_base = os.environ.get("LOCALAPPDATA" if os.name == "nt" else "XDG_CACHE_HOME", "").strip()
    base = Path(runner_temp or cache_base or Path.home() / ".cache")
    return base / "duplix-cache" / safe_slug


def _serialize_dt(value: datetime | None) -> str | None:
    return value.isoformat() if value is not None else None


def _deserialize_dt(value: Any) -> datetime | None:
    if not isinstance(value, str) or not value:
        return None
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None


def _issue_to_dict(issue: IssueRecord) -> dict[str, Any]:
    return {
        "issue_id": issue.issue_id,
        "number": issue.number,
        "title": redact_sensitive_text(issue.title[:1024]),
        "body": redact_sensitive_text(issue.body[:65536]),
        "state": issue.state,
        "state_reason": issue.state_reason,
        "labels": sorted(issue.labels),
        "author_login": issue.author_login,
        "author_type": issue.author_type,
        "created_at": _serialize_dt(issue.created_at),
        "updated_at": _serialize_dt(issue.updated_at),
        "closed_at": _serialize_dt(issue.closed_at),
    }


def _issue_from_dict(raw: Any) -> IssueRecord | None:
    if not isinstance(raw, dict):
        return None
    issue_id = raw.get("issue_id")
    number = raw.get("number")
    title = raw.get("title")
    body = raw.get("body")
    state = raw.get("state")
    if (
        not isinstance(issue_id, int)
        or not isinstance(number, int)
        or not isinstance(title, str)
        or not isinstance(body, str)
        or not isinstance(state, str)
    ):
        return None
    labels_raw = raw.get("labels")
    labels = (
        frozenset(str(item).casefold() for item in labels_raw if isinstance(item, str))
        if isinstance(labels_raw, list)
        else frozenset()
    )
    return IssueRecord(
        issue_id=issue_id,
        number=number,
        title=title,
        body=body,
        state=state,
        state_reason=raw.get("state_reason") if isinstance(raw.get("state_reason"), str) else None,
        labels=labels,
        author_login=str(raw.get("author_login", "")),
        author_type=str(raw.get("author_type", "User")),
        created_at=_deserialize_dt(raw.get("created_at")),
        updated_at=_deserialize_dt(raw.get("updated_at")),
        closed_at=_deserialize_dt(raw.get("closed_at")),
    )


class DuplixCache:
    """Bounded, SHA-256-verified JSON store for HTTP ETags and issue records."""

    def __init__(self, repository: str, config: CacheConfig, directory: Path | None = None) -> None:
        self._repository = validate_repository(repository)
        self._config = config
        self._dir = directory if directory is not None else default_cache_directory(self._repository)
        self._file = self._dir / "corpus_v1.json"
        self._etags: dict[str, str] = {}
        self._pages: dict[str, list[int]] = {}
        self._page_has_next: dict[str, bool] = {}
        self._issues: dict[int, IssueRecord] = {}
        if self._config.enabled:
            self._load()

    @property
    def path(self) -> Path:
        return self._file

    def get_page(self, cache_key: str) -> tuple[str, tuple[IssueRecord, ...], bool] | None:
        if not self._config.enabled:
            return None
        etag = self._etags.get(cache_key)
        numbers = self._pages.get(cache_key)
        if not etag or numbers is None:
            return None
        records: list[IssueRecord] = []
        for num in numbers:
            rec = self._issues.get(num)
            if rec is None:
                return None
            records.append(rec)
        return etag, tuple(records), bool(self._page_has_next.get(cache_key, False))

    def put_page(
        self,
        cache_key: str,
        etag: str,
        records: tuple[IssueRecord, ...],
        *,
        has_next: bool = False,
    ) -> None:
        if not self._config.enabled or not etag:
            return
        self._etags[cache_key] = etag
        self._pages[cache_key] = [item.number for item in records]
        self._page_has_next[cache_key] = has_next
        for item in records:
            self._issues[item.number] = item

    def save(self) -> None:
        if not self._config.enabled:
            return
        ordered_issues = sorted(
            self._issues.values(),
            key=lambda item: item.number,
            reverse=True,
        )[: self._config.max_entries]
        kept_numbers = {item.number for item in ordered_issues}
        filtered_pages = {
            key: nums for key, nums in self._pages.items() if all(num in kept_numbers for num in nums)
        }
        filtered_etags = {key: val for key, val in self._etags.items() if key in filtered_pages}
        filtered_has_next = {key: bool(self._page_has_next.get(key, False)) for key in filtered_pages}

        body_obj = {
            "schema_version": CACHE_SCHEMA_VERSION,
            "repository": self._repository,
            "saved_at": int(time.time()),
            "etags": filtered_etags,
            "pages": filtered_pages,
            "page_has_next": filtered_has_next,
            "issues": [_issue_to_dict(item) for item in ordered_issues],
        }
        canonical_payload = json.dumps(body_obj, sort_keys=True, separators=(",", ":"))
        if len(canonical_payload.encode("utf-8")) > self._config.max_bytes:
            return

        digest = hashlib.sha256(canonical_payload.encode("utf-8")).hexdigest()
        envelope = {
            "sha256": digest,
            "payload": body_obj,
        }
        encoded = json.dumps(envelope, separators=(",", ":")).encode("utf-8")
        if len(encoded) > self._config.max_bytes:
            return

        self._dir.mkdir(mode=0o700, parents=True, exist_ok=True)
        tmp_path: Path | None = None
        try:
            with tempfile.NamedTemporaryFile(dir=self._dir, delete=False) as temporary:
                tmp_path = Path(temporary.name)
                temporary.write(encoded)
            tmp_path.replace(self._file)
        finally:
            if tmp_path is not None:
                tmp_path.unlink(missing_ok=True)

    def _read_payload(self) -> dict[str, Any] | None:
        if not self._file.is_file():
            return None
        try:
            if self._file.stat().st_size > self._config.max_bytes:
                return None
            envelope = json.loads(self._file.read_text(encoding="utf-8"))
        except (OSError, UnicodeDecodeError, json.JSONDecodeError):
            return None

        if not isinstance(envelope, dict):
            return None
        expected_digest = envelope.get("sha256")
        payload = envelope.get("payload")
        if not isinstance(expected_digest, str) or not isinstance(payload, dict):
            return None

        canonical_payload = json.dumps(payload, sort_keys=True, separators=(",", ":"))
        actual_digest = hashlib.sha256(canonical_payload.encode("utf-8")).hexdigest()
        return payload if actual_digest == expected_digest else None

    def _is_current(self, payload: dict[str, Any]) -> bool:
        if payload.get("schema_version") != CACHE_SCHEMA_VERSION:
            return False
        if payload.get("repository") != self._repository:
            return False
        saved_at = payload.get("saved_at")
        return isinstance(saved_at, int) and int(time.time()) - saved_at <= self._config.ttl_seconds

    def _load(self) -> None:
        payload = self._read_payload()
        if payload is None or not self._is_current(payload):
            return

        raw_issues = payload.get("issues")
        raw_etags = payload.get("etags")
        raw_pages = payload.get("pages")
        if (
            not isinstance(raw_issues, list)
            or not isinstance(raw_etags, dict)
            or not isinstance(raw_pages, dict)
        ):
            return

        loaded_issues: dict[int, IssueRecord] = {}
        for item in raw_issues[: self._config.max_entries]:
            parsed = _issue_from_dict(item)
            if parsed is not None:
                loaded_issues[parsed.number] = parsed
        self._issues = loaded_issues

        self._load_pages(raw_etags, raw_pages, payload.get("page_has_next"))

    def _load_pages(self, raw_etags: dict[str, Any], raw_pages: dict[str, Any], raw_has_next: Any) -> None:
        self._etags = {
            str(k): str(v) for k, v in raw_etags.items() if isinstance(k, str) and isinstance(v, str)
        }
        self._pages = {
            str(k): [int(n) for n in v if isinstance(n, int)]
            for k, v in raw_pages.items()
            if isinstance(k, str) and isinstance(v, list)
        }
        if isinstance(raw_has_next, dict):
            self._page_has_next = {str(k): bool(v) for k, v in raw_has_next.items() if isinstance(k, str)}
