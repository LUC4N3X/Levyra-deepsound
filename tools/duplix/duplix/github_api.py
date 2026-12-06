"""Zero-dependency HTTPS GitHub REST client with ETag caching and rate-limit safety."""

from __future__ import annotations

import json
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime
from typing import Any

from duplix.cache import DuplixCache
from duplix.config import DuplixConfig
from duplix.models import IssueComment, IssueRecord
from duplix.security import (
    DuplixSecurityError,
    redact_sensitive_text,
    validate_api_url,
    validate_repository,
)

API_VERSION = "2022-11-28"
USER_AGENT = "DupliX/1.0"
MAX_RESPONSE_BYTES = 10 * 1024 * 1024
LINK_NEXT_TOKEN = 'rel="next"'


class DuplixApiError(RuntimeError):
    """Raised on non-recoverable GitHub REST API errors (always secret-redacted)."""


class DuplixRateLimitError(DuplixApiError):
    """Raised when GitHub primary or secondary rate limits cannot be waited out safely."""


class _SameOriginHttpsRedirectHandler(urllib.request.HTTPRedirectHandler):
    def __init__(self, allowed_hosts: frozenset[str]) -> None:
        super().__init__()
        self._allowed_hosts = allowed_hosts

    def redirect_request(
        self,
        req: urllib.request.Request,
        fp: Any,
        code: int,
        msg: str,
        headers: Any,
        newurl: str,
    ) -> urllib.request.Request | None:
        resolved = urllib.parse.urljoin(req.full_url, newurl)
        validate_api_url(resolved, self._allowed_hosts)
        redirected = super().redirect_request(req, fp, code, msg, headers, resolved)
        if redirected is not None:
            orig_host = (urllib.parse.urlparse(req.full_url).hostname or "").casefold()
            dest_host = (urllib.parse.urlparse(resolved).hostname or "").casefold()
            if orig_host != dest_host:
                redirected.headers.pop("Authorization", None)
                redirected.unredirected_hdrs.pop("Authorization", None)
        return redirected


def parse_iso_timestamp(value: Any) -> datetime | None:
    if not isinstance(value, str) or not value:
        return None
    try:
        return datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None


def parse_issue_payload(raw: Any) -> IssueRecord | None:
    if not isinstance(raw, dict):
        return None
    is_pr = "pull_request" in raw
    issue_id = raw.get("id")
    number = raw.get("number")
    title = raw.get("title")
    state = raw.get("state")
    if (
        not isinstance(issue_id, int)
        or not isinstance(number, int)
        or not isinstance(title, str)
        or not isinstance(state, str)
    ):
        return None

    body = raw.get("body")
    user_obj = raw.get("user") if isinstance(raw.get("user"), dict) else {}
    author_login = str(user_obj.get("login", "")) if isinstance(user_obj, dict) else ""
    author_type = str(user_obj.get("type", "User")) if isinstance(user_obj, dict) else "User"

    raw_labels = raw.get("labels")
    labels: set[str] = set()
    if isinstance(raw_labels, list):
        for entry in raw_labels:
            if isinstance(entry, dict) and isinstance(entry.get("name"), str):
                labels.add(entry["name"].strip().casefold())
            elif isinstance(entry, str):
                labels.add(entry.strip().casefold())

    state_reason = raw.get("state_reason")
    return IssueRecord(
        issue_id=issue_id,
        number=number,
        title=title,
        body=body if isinstance(body, str) else "",
        state=state.casefold(),
        state_reason=state_reason.casefold() if isinstance(state_reason, str) else None,
        labels=frozenset(labels),
        author_login=author_login,
        author_type=author_type,
        created_at=parse_iso_timestamp(raw.get("created_at")),
        updated_at=parse_iso_timestamp(raw.get("updated_at")),
        closed_at=parse_iso_timestamp(raw.get("closed_at")),
        is_pull_request=is_pr,
    )


def parse_comment_payload(raw: Any) -> IssueComment | None:
    if not isinstance(raw, dict):
        return None
    comment_id = raw.get("id")
    body = raw.get("body")
    if not isinstance(comment_id, int) or not isinstance(body, str):
        return None
    user_obj = raw.get("user") if isinstance(raw.get("user"), dict) else {}
    login = str(user_obj.get("login", ""))
    user_type = str(user_obj.get("type", "User"))
    return IssueComment(
        comment_id=comment_id,
        body=body,
        author_login=login,
        author_type=user_type,
    )


def _extract_next_link(link_header: str | None) -> str | None:
    if not link_header:
        return None
    for part in link_header.split(","):
        segments = [seg.strip() for seg in part.split(";")]
        if len(segments) < 2 or LINK_NEXT_TOKEN not in segments[1:]:
            continue
        url_part = segments[0]
        if url_part.startswith("<") and url_part.endswith(">"):
            return url_part[1:-1]
    return None


class GitHubRestClient:
    """Least-privilege GitHub Issues REST client (never closes issues)."""

    def __init__(
        self,
        repository: str,
        credential: str | None,
        config: DuplixConfig,
        *,
        api_base_url: str = "https://api.github.com",
        cache: DuplixCache | None = None,
        timeout_seconds: float = 25.0,
        max_rate_wait_seconds: float = 30.0,
    ) -> None:
        self._repository = validate_repository(repository)
        self._config = config
        self._base_url = validate_api_url(api_base_url, config.security.allowed_api_hosts)
        self._credential = (credential or "").strip()
        self._cache = cache
        self._timeout = timeout_seconds
        self._max_rate_wait = max_rate_wait_seconds
        self._opener = urllib.request.build_opener(
            _SameOriginHttpsRedirectHandler(config.security.allowed_api_hosts)
        )

    @property
    def repository(self) -> str:
        return self._repository

    def _issues_root(self) -> str:
        return f"{self._base_url}/repos/{self._repository}/issues"

    def _labels_root(self) -> str:
        return f"{self._base_url}/repos/{self._repository}/labels"

    def _compute_retry_delay(self, headers: Any, attempt: int) -> float | None:
        retry_after = headers.get("Retry-After") if headers else None
        if retry_after:
            try:
                wait = float(retry_after)
                return wait if wait <= self._max_rate_wait else None
            except ValueError:
                pass
        remaining = headers.get("X-RateLimit-Remaining") if headers else None
        reset_raw = headers.get("X-RateLimit-Reset") if headers else None
        if remaining == "0" and reset_raw:
            try:
                wait = max(0.5, float(reset_raw) - time.time() + 0.5)
                return wait if wait <= self._max_rate_wait else None
            except ValueError:
                return None
        return min(float(2**attempt), self._max_rate_wait)

    def _request_json(
        self,
        method: str,
        url: str,
        *,
        payload: dict[str, Any] | None = None,
        etag: str | None = None,
        expected_statuses: frozenset[int] = frozenset({200}),
    ) -> tuple[int, Any, dict[str, str]]:
        validate_api_url(url, self._config.security.allowed_api_hosts)
        body_bytes = json.dumps(payload).encode("utf-8") if payload is not None else None

        headers: dict[str, str] = {
            "Accept": "application/vnd.github+json",
            "User-Agent": USER_AGENT,
            "X-GitHub-Api-Version": API_VERSION,
        }
        if self._credential:
            headers["Authorization"] = f"Bearer {self._credential}"
        if body_bytes is not None:
            headers["Content-Type"] = "application/json; charset=utf-8"
        if etag:
            headers["If-None-Match"] = etag

        for attempt in range(3):
            req = urllib.request.Request(url, data=body_bytes, headers=headers, method=method)
            try:
                with self._opener.open(req, timeout=self._timeout) as resp:
                    status = int(resp.status)
                    resp_headers = {k.casefold(): v for k, v in resp.headers.items()}
                    raw_data = resp.read(MAX_RESPONSE_BYTES + 1)
                    if len(raw_data) > MAX_RESPONSE_BYTES:
                        raise DuplixApiError("GitHub API response exceeded safety size limit.")
                    parsed = json.loads(raw_data.decode("utf-8")) if raw_data else None
                    if status not in expected_statuses:
                        raise DuplixApiError(f"Unexpected HTTP {status} from GitHub API on {method}.")
                    return status, parsed, resp_headers
            except urllib.error.HTTPError as exc:
                status = int(exc.code)
                err_headers = exc.headers
                try:
                    err_raw = exc.read(65536).decode("utf-8", errors="replace")
                except OSError:
                    err_raw = ""
                finally:
                    exc.close()

                if status == 304 and 304 in expected_statuses:
                    return 304, None, {k.casefold(): v for k, v in err_headers.items()}

                if status in expected_statuses:
                    parsed_err = None
                    if err_raw:
                        try:
                            parsed_err = json.loads(err_raw)
                        except json.JSONDecodeError:
                            parsed_err = None
                    return status, parsed_err, {k.casefold(): v for k, v in err_headers.items()}

                is_rate_limit = status == 429 or (
                    status == 403
                    and (
                        (err_headers and err_headers.get("X-RateLimit-Remaining") == "0")
                        or "rate limit" in err_raw.casefold()
                        or "secondary rate" in err_raw.casefold()
                    )
                )
                if is_rate_limit:
                    delay = self._compute_retry_delay(err_headers, attempt)
                    if delay is not None and attempt < 2:
                        time.sleep(delay)
                        continue
                    safe_msg = redact_sensitive_text(err_raw[:240])
                    raise DuplixRateLimitError(
                        f"GitHub API rate limit reached (HTTP {status}): {safe_msg}"
                    ) from None

                if status in {500, 502, 503, 504} and attempt < 2:
                    time.sleep(min(2.0 * (attempt + 1), 8.0))
                    continue

                safe_msg = redact_sensitive_text(err_raw[:240])
                raise DuplixApiError(f"GitHub API {method} failed with HTTP {status}: {safe_msg}") from None
            except (urllib.error.URLError, TimeoutError, OSError) as exc:
                if attempt < 2:
                    time.sleep(1.5 * (attempt + 1))
                    continue
                safe_reason = redact_sensitive_text(str(exc))
                raise DuplixApiError(f"Network error contacting GitHub API: {safe_reason}") from None
            except DuplixSecurityError:
                raise

        raise DuplixApiError(f"Exhausted retries for GitHub API {method}.")

    def get_issue(self, issue_number: int) -> IssueRecord:
        if issue_number <= 0:
            raise DuplixApiError(f"Invalid issue number: {issue_number}")
        url = f"{self._issues_root()}/{issue_number}"
        _, payload, _ = self._request_json("GET", url)
        parsed = parse_issue_payload(payload)
        if parsed is None:
            raise DuplixApiError(f"Invalid issue payload returned for #{issue_number}.")
        return parsed

    def list_issues(self, state: str, sort: str, limit: int) -> tuple[IssueRecord, ...]:
        if limit <= 0:
            return ()
        per_page = min(100, limit)
        query = urllib.parse.urlencode(
            {
                "state": state,
                "sort": sort,
                "direction": "desc",
                "per_page": per_page,
            }
        )
        next_url: str | None = f"{self._issues_root()}?{query}"
        collected: list[IssueRecord] = []
        page_index = 0

        while next_url is not None and len(collected) < limit and page_index < 60:
            page_index += 1
            cache_key = f"{state}:{sort}:p{page_index}:n{per_page}"
            cached_etag: str | None = None
            cached_records: tuple[IssueRecord, ...] | None = None
            cached_has_next = False
            if self._cache is not None:
                hit = self._cache.get_page(cache_key)
                if hit is not None:
                    cached_etag, cached_records, cached_has_next = hit

            status, payload, headers = self._request_json(
                "GET",
                next_url,
                etag=cached_etag,
                expected_statuses=frozenset({200, 304}),
            )
            if status == 304 and cached_records is not None:
                collected.extend(item for item in cached_records if not item.is_pull_request)
                if not cached_has_next:
                    break
                next_page = page_index + 1
                next_query = urllib.parse.urlencode(
                    {
                        "state": state,
                        "sort": sort,
                        "direction": "desc",
                        "per_page": per_page,
                        "page": next_page,
                    }
                )
                next_url = f"{self._issues_root()}?{next_query}"
                continue

            if not isinstance(payload, list):
                raise DuplixApiError("Expected a JSON array when listing repository issues.")

            page_records: list[IssueRecord] = []
            for raw_item in payload:
                record = parse_issue_payload(raw_item)
                if record is not None and not record.is_pull_request:
                    page_records.append(record)

            next_link = _extract_next_link(headers.get("link"))
            if next_link:
                validate_api_url(next_link, self._config.security.allowed_api_hosts)
            new_etag = headers.get("etag", "")
            if self._cache is not None and new_etag:
                self._cache.put_page(
                    cache_key,
                    new_etag,
                    tuple(page_records),
                    has_next=bool(next_link),
                )

            collected.extend(page_records)
            next_url = next_link

        return tuple(collected[:limit])

    def list_issue_comments(self, issue_number: int, limit: int = 200) -> tuple[IssueComment, ...]:
        next_url: str | None = f"{self._issues_root()}/{issue_number}/comments?per_page=100"
        comments: list[IssueComment] = []
        pages = 0
        while next_url is not None and len(comments) < limit and pages < 10:
            pages += 1
            _, payload, headers = self._request_json("GET", next_url)
            if not isinstance(payload, list):
                break
            for item in payload:
                parsed = parse_comment_payload(item)
                if parsed is not None:
                    comments.append(parsed)
            next_link = _extract_next_link(headers.get("link"))
            if next_link:
                validate_api_url(next_link, self._config.security.allowed_api_hosts)
            next_url = next_link
        return tuple(comments[:limit])

    def create_comment(self, issue_number: int, body: str) -> int:
        url = f"{self._issues_root()}/{issue_number}/comments"
        _, payload, _ = self._request_json(
            "POST",
            url,
            payload={"body": body},
            expected_statuses=frozenset({201}),
        )
        if isinstance(payload, dict) and isinstance(payload.get("id"), int):
            return int(payload["id"])
        return 0

    def update_comment(self, comment_id: int, body: str) -> None:
        url = f"{self._issues_root()}/comments/{comment_id}"
        self._request_json(
            "PATCH",
            url,
            payload={"body": body},
            expected_statuses=frozenset({200}),
        )

    def ensure_label(self, name: str, color: str, description: str) -> None:
        encoded = urllib.parse.quote(name, safe="")
        get_url = f"{self._labels_root()}/{encoded}"
        status, _, _ = self._request_json(
            "GET",
            get_url,
            expected_statuses=frozenset({200, 404}),
        )
        if status == 200:
            return
        self._request_json(
            "POST",
            self._labels_root(),
            payload={
                "name": name,
                "color": color.lstrip("#"),
                "description": description,
            },
            expected_statuses=frozenset({201, 422}),
        )

    def add_label(self, issue_number: int, label_name: str) -> None:
        url = f"{self._issues_root()}/{issue_number}/labels"
        self._request_json(
            "POST",
            url,
            payload={"labels": [label_name]},
            expected_statuses=frozenset({200}),
        )

    def remove_label(self, issue_number: int, label_name: str) -> None:
        encoded = urllib.parse.quote(label_name, safe="")
        url = f"{self._issues_root()}/{issue_number}/labels/{encoded}"
        self._request_json(
            "DELETE",
            url,
            expected_statuses=frozenset({200, 204, 404}),
        )
