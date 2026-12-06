"""Crash signature, stack trace, ANR, native tombstone, and error-code analysis."""

from __future__ import annotations

import re

from duplix.models import DiagnosticProfile

R8_MAP_HEADER_RE = re.compile(r"(?im)^\s*r8\s+map\s+id\s*:\s*([0-9a-f]{16,64})\b")
R8_INLINE_MAP_RE = re.compile(r"r8-map-id-([0-9a-f]{16,64}):(\d+)", re.IGNORECASE)
CRASH_THREAD_RE = re.compile(r"(?im)^\s*thread\s*:\s*([^\n(]+)")
ANR_SUBJECT_RE = re.compile(r"(?im)^\s*subject\s*:\s*(.+)$")
DALVIK_THREAD_HEADER_RE = re.compile(r'^\s*"([^"]+)"\s+prio=\d+')
TRUNCATED_MARKER_RE = re.compile(
    r"(?i)(?:\[\.{2,}\s*truncated|this preview is shortened to fit the github link)"
)

EXCEPTION_LINE_RE = re.compile(
    r"(?m)^\s*(?:caused\s+by:\s*)?"
    r"((?:[A-Za-z_$][\w$]*\.)*[A-Z][\w$]*(?:Exception|Error|Throwable))"
    r"(?:\s*:\s*(.+))?$"
)
INLINE_EXCEPTION_RE = re.compile(r"\b((?:[A-Za-z_$][\w$]*\.)*[A-Z][\w$]*(?:Exception|Error|Throwable))\b")
TITLE_CRASH_TYPE_RE = re.compile(r"(?i)\[\s*crash\s*\]\s*([A-Za-z0-9_$.]+)")

JAVA_FRAME_RE = re.compile(r"\bat\s+([A-Za-z_$][\w$]*(?:\.[A-Za-z0-9_$<>-]+)+)\(([^()\n]{1,180})\)")
NATIVE_FRAME_RE = re.compile(
    r"^\s*(?:native:\s*)?#\d+\s+pc\s+[0-9a-fA-F]+\s+(\S+)(?:\s+\(([^()\n]{1,180})\))?"
)
HTTP_STATUS_RE = re.compile(
    r"(?i)\b(?:http(?:\s+status)?|status\s+code|response\s+code|error\s+code)\s*[:=#]?\s*(4\d\d|5\d\d)\b"
)
NAMED_ERROR_CODE_RE = re.compile(
    r"\b(ERROR_CODE_[A-Z0-9_]{3,60}|SQLITE_[A-Z0-9_]{2,40}|E(?:ACCES|PERM|NOENT|IO|NOSPC|TIMEDOUT|CONNREFUSED|CONNRESET))\b"
)
PLAYBACK_ENDED_ZERO_RE = re.compile(
    r"(?is)\bstate\s*:\s*ENDED\b.*?\bbuffered_ms\s*:\s*0\b.*?\baudio_output_path\s*:\s*none\b"
)

GENERIC_EXCEPTION_SIMPLE_NAMES: frozenset[str] = frozenset(
    {
        "Exception",
        "RuntimeException",
        "IllegalArgumentException",
        "IllegalStateException",
        "NullPointerException",
        "IndexOutOfBoundsException",
        "ArrayIndexOutOfBoundsException",
        "UnsupportedOperationException",
        "ConcurrentModificationException",
        "OutOfMemoryError",
        "IOException",
        "ExecutionException",
        "CancellationException",
        "Throwable",
        "Error",
    }
)

PLUMBING_FRAME_PREFIXES: tuple[str, ...] = (
    "android.app.ActivityThread.main",
    "android.os.Handler.dispatchMessage",
    "android.os.Handler.handleCallback",
    "android.os.HandlerThread.run",
    "android.os.Looper.loop",
    "com.android.internal.os.RuntimeInit",
    "com.android.internal.os.ZygoteInit",
    "dalvik.system.",
    "java.lang.Thread.run",
    "java.lang.reflect.Method.invoke",
    "java.util.concurrent.ThreadPoolExecutor",
    "java.util.concurrent.Executors",
    "kotlin.coroutines.jvm.internal.BaseContinuationImpl.resumeWith",
    "kotlinx.coroutines.DispatchedTask.run",
    "kotlinx.coroutines.scheduling.CoroutineScheduler",
)

FRAMEWORK_PACKAGE_PREFIXES: tuple[str, ...] = (
    "android.",
    "androidx.",
    "com.android.",
    "java.",
    "javax.",
    "jdk.",
    "kotlin.",
    "kotlinx.",
    "libcore.",
    "sun.",
)

PLUMBING_NATIVE_SYMBOLS: tuple[str, ...] = (
    "syscall",
    "__futex_wait_ex",
    "pthread_cond_wait",
    "pthread_cond_timedwait",
    "__pthread_start",
    "__start_thread",
    "__epoll_pwait",
    "epoll_pwait",
    "ioctl",
    "std::__1::condition_variable::wait",
)

GENERIC_OOM_MESSAGE_RE = re.compile(
    r"(?i)^failed to allocate a \d+ byte allocation with .*?heap free after gc\.?$"
)
GENERIC_UNCAUGHT_PROSE_RE = re.compile(r"(?i)\bclosed unexpectedly because of an uncaught [A-Za-z0-9_$.]+\.?")
QUOTED_DOUBLE_RE = re.compile(r'"[^"\n]{1,120}"')
QUOTED_SINGLE_RE = re.compile(r"'[^'\n]{1,120}'")
HEX_TOKEN_RE = re.compile(r"\b0x[0-9a-fA-F]+\b|\b(?=[0-9a-fA-F]*\d)[0-9a-fA-F]{8,}\b")
DYNAMIC_NUMBER_RE = re.compile(r"\b\d+(?:\.\d+)?(?:ms|kb|mb|gb|s|px|dp)?\b", re.IGNORECASE)
WHITESPACE_RE = re.compile(r"\s+")
WORKER_SUFFIX_RE = re.compile(r"-\d+\b")


def _simple_exception_name(qualified: str) -> str:
    return qualified.rsplit(".", 1)[-1]


def _is_obfuscated_class(qualified_method: str) -> bool:
    parts = qualified_method.split(".")
    if len(parts) < 2:
        return False
    owner = parts[-2]
    if len(parts) == 2 and len(owner) <= 3 and owner.islower():
        return True
    return len(parts) == 2 and len(owner) <= 4 and any(ch.isdigit() for ch in owner)


def _normalize_exception_message(raw_message: str) -> str:
    msg = raw_message.strip()
    if not msg:
        return ""
    if GENERIC_OOM_MESSAGE_RE.match(msg):
        return ""
    if GENERIC_UNCAUGHT_PROSE_RE.search(msg):
        return ""
    msg = QUOTED_DOUBLE_RE.sub("<str>", msg)
    msg = QUOTED_SINGLE_RE.sub("<str>", msg)
    msg = HEX_TOKEN_RE.sub("<hex>", msg)
    msg = DYNAMIC_NUMBER_RE.sub("<num>", msg)
    msg = WHITESPACE_RE.sub(" ", msg).strip(" .:-").casefold()
    if len(msg) < 6 or msg in {"<str>", "<num>", "<hex>", "null"}:
        return ""
    return msg[:200]


def _normalize_anr_subject(raw_subject: str) -> str:
    cleaned = HEX_TOKEN_RE.sub("", raw_subject)
    cleaned = DYNAMIC_NUMBER_RE.sub("<num>", cleaned)
    cleaned = WHITESPACE_RE.sub(" ", cleaned).strip().casefold()
    return cleaned[:180]


def _filter_relevant_thread_lines(
    text: str,
    app_keywords: tuple[str, ...] = (),
) -> list[str]:
    lines = text.splitlines()
    has_dalvik_headers = any(DALVIK_THREAD_HEADER_RE.match(line) for line in lines)
    if not has_dalvik_headers:
        return lines

    selected: list[str] = []
    in_thread_section = False
    capture_current_thread = True
    for line in lines:
        header = DALVIK_THREAD_HEADER_RE.match(line)
        if header is not None:
            in_thread_section = True
            thread_name = header.group(1).casefold()
            capture_current_thread = thread_name in {"main", "renderthread"} or any(
                kw in thread_name for kw in app_keywords
            )
            if capture_current_thread:
                selected.append(line)
            continue
        if not in_thread_section or capture_current_thread:
            selected.append(line)
    return selected


def extract_diagnostics(
    title: str,
    diagnostic_text: str,
    prose_text: str = "",
    app_package_prefixes: tuple[str, ...] = (),
) -> DiagnosticProfile:
    combined = "\n".join(part for part in (diagnostic_text, prose_text) if part)
    is_truncated = TRUNCATED_MARKER_RE.search(combined) is not None

    r8_map_id = ""
    header_map = R8_MAP_HEADER_RE.search(combined)
    if header_map:
        r8_map_id = header_map.group(1).lower()[:16]
    else:
        inline_map = R8_INLINE_MAP_RE.search(combined)
        if inline_map:
            r8_map_id = inline_map.group(1).lower()[:16]

    crash_thread = ""
    thread_match = CRASH_THREAD_RE.search(combined)
    if thread_match:
        raw_thread = thread_match.group(1).strip()
        crash_thread = WORKER_SUFFIX_RE.sub("", raw_thread).casefold()[:64]

    anr_subject = ""
    subject_match = ANR_SUBJECT_RE.search(combined)
    if subject_match:
        anr_subject = _normalize_anr_subject(subject_match.group(1))

    exceptions: list[str] = []
    messages: list[str] = []
    for exc_match in EXCEPTION_LINE_RE.finditer(combined):
        exc_name = _simple_exception_name(exc_match.group(1))
        if exc_name not in exceptions:
            exceptions.append(exc_name)
        raw_msg = exc_match.group(2) or ""
        norm_msg = _normalize_exception_message(raw_msg)
        if norm_msg and norm_msg not in messages:
            messages.append(norm_msg)

    title_crash = TITLE_CRASH_TYPE_RE.search(title)
    title_marker = title_crash.group(1) if title_crash else ""
    if not exceptions:
        for inline_exc in INLINE_EXCEPTION_RE.findall(f"{title}\n{combined}"):
            simple = _simple_exception_name(inline_exc)
            if simple not in exceptions:
                exceptions.append(simple)

    app_keywords = tuple(
        pkg.strip(".").rsplit(".", 1)[-1].casefold() for pkg in app_package_prefixes if pkg.strip(".")
    )
    relevant_lines = _filter_relevant_thread_lines(combined, app_keywords)
    culprit_frames: list[str] = []
    boundary_frames: list[str] = []
    external_modules: list[str] = []

    for line in relevant_lines:
        java_matches = list(JAVA_FRAME_RE.finditer(line))
        if java_matches:
            for java_match in java_matches:
                method_ref = java_match.group(1)
                source_ref = java_match.group(2)
                if method_ref.startswith(PLUMBING_FRAME_PREFIXES):
                    continue

                if "SystemWebView" in source_ref or method_ref.startswith("com.google.android.gms."):
                    mod_tag = "webview_gms"
                    if mod_tag not in external_modules:
                        external_modules.append(mod_tag)

                inline_r8 = R8_INLINE_MAP_RE.search(source_ref)
                frame_map_id = inline_r8.group(1).lower()[:16] if inline_r8 else r8_map_id
                line_num = inline_r8.group(2) if inline_r8 else ""
                if not line_num and ":" in source_ref:
                    tail = source_ref.rsplit(":", 1)[-1]
                    if tail.isdigit():
                        line_num = tail

                if app_package_prefixes and method_ref.startswith(app_package_prefixes):
                    if method_ref not in culprit_frames:
                        culprit_frames.append(method_ref)
                elif _is_obfuscated_class(method_ref):
                    if frame_map_id and line_num:
                        scoped = f"r8:{frame_map_id}:{method_ref}:{line_num}"
                        if scoped not in culprit_frames:
                            culprit_frames.append(scoped)
                elif method_ref.startswith(FRAMEWORK_PACKAGE_PREFIXES):
                    if method_ref not in boundary_frames:
                        boundary_frames.append(method_ref)
                else:
                    if method_ref not in culprit_frames:
                        culprit_frames.append(method_ref)
            continue

        native_match = NATIVE_FRAME_RE.match(line)
        if native_match:
            binary_path = native_match.group(1)
            symbol_info = (native_match.group(2) or "").strip()
            symbol_name = symbol_info.split("+", 1)[0].strip()
            if any(plumb in symbol_name for plumb in PLUMBING_NATIVE_SYMBOLS):
                continue
            lib_name = binary_path.rsplit("/", 1)[-1]
            if lib_name in {"libc.so", "libc++.so", "libart.so"} and not symbol_name:
                continue
            if lib_name == "[redacted]":
                continue
            if symbol_name and symbol_name != "???":
                native_sig = f"native:{lib_name}:{symbol_name}"
                lowered_bin = binary_path.casefold()
                if app_keywords and any(kw in lowered_bin for kw in app_keywords):
                    if native_sig not in culprit_frames:
                        culprit_frames.append(native_sig)
                elif native_sig not in boundary_frames:
                    boundary_frames.append(native_sig)
            elif lib_name and lib_name not in external_modules:
                external_modules.append(lib_name)

    error_codes: list[str] = []
    for http_match in HTTP_STATUS_RE.finditer(combined):
        code = f"http_{http_match.group(1)}"
        if code not in error_codes:
            error_codes.append(code)
    for named_match in NAMED_ERROR_CODE_RE.finditer(combined):
        code = named_match.group(1).lower()
        if code not in error_codes:
            error_codes.append(code)
    if PLAYBACK_ENDED_ZERO_RE.search(combined):
        error_codes.append("playback_state_ended_zero_buffer")

    failure_kind = "none"
    lower_title = title.casefold()
    if anr_subject or title_marker.casefold() == "anr" or re.search(r"\banr\b", lower_title):
        failure_kind = "anr"
    elif (
        title_marker.casefold() == "nativecrash"
        or "nativecrash" in lower_title
        or "sigsegv" in combined.casefold()
    ):
        failure_kind = "native_crash"
    elif exceptions:
        failure_kind = "exception"
    elif error_codes:
        failure_kind = "error_code"

    root_exception = exceptions[-1] if exceptions else ""
    is_generic = bool(root_exception and root_exception in GENERIC_EXCEPTION_SIMPLE_NAMES)

    return DiagnosticProfile(
        failure_kind=failure_kind,
        exception_types=tuple(exceptions[:6]),
        root_exception=root_exception,
        is_generic_exception=is_generic,
        normalized_messages=tuple(messages[:4]),
        culprit_frames=tuple(culprit_frames[:10]),
        boundary_frames=tuple(boundary_frames[:8]),
        external_modules=tuple(external_modules[:6]),
        error_codes=tuple(error_codes[:8]),
        anr_subject=anr_subject,
        crash_thread=crash_thread,
        r8_map_id=r8_map_id,
        is_truncated_dump=is_truncated,
    )


def _jaccard(left: tuple[str, ...], right: tuple[str, ...]) -> float:
    if not left or not right:
        return 0.0
    set_l = set(left)
    set_r = set(right)
    union = len(set_l | set_r)
    return len(set_l & set_r) / union if union else 0.0


def _message_similarity(left: tuple[str, ...], right: tuple[str, ...]) -> float:
    if not left or not right:
        return 0.0
    if set(left) & set(right):
        return 1.0
    best = 0.0
    for msg_l in left:
        words_l = {w for w in msg_l.split() if len(w) >= 3 and not w.startswith("<")}
        if not words_l:
            continue
        for msg_r in right:
            words_r = {w for w in msg_r.split() if len(w) >= 3 and not w.startswith("<")}
            if not words_r:
                continue
            overlap = len(words_l & words_r) / len(words_l | words_r)
            if overlap > best:
                best = overlap
    return best


def compare_diagnostics(
    query: DiagnosticProfile,
    candidate: DiagnosticProfile,
) -> tuple[float, float, str]:
    """Return (diagnostic_similarity, cause_divergence_penalty, reason_label)."""
    if not query.has_structured_signal and not candidate.has_structured_signal:
        return 0.0, 0.0, ""

    if (
        query.failure_kind != "none"
        and candidate.failure_kind != "none"
        and query.failure_kind != candidate.failure_kind
    ):
        return 0.0, 0.45, ""

    culprit_overlap = _jaccard(query.culprit_frames, candidate.culprit_frames)
    top_culprit_exact = bool(
        query.culprit_frames
        and candidate.culprit_frames
        and query.culprit_frames[0] == candidate.culprit_frames[0]
    )
    boundary_overlap = _jaccard(query.boundary_frames, candidate.boundary_frames)
    top_boundary_exact = bool(
        query.boundary_frames
        and candidate.boundary_frames
        and query.boundary_frames[0] == candidate.boundary_frames[0]
    )
    msg_sim = _message_similarity(query.normalized_messages, candidate.normalized_messages)
    code_overlap = _jaccard(query.error_codes, candidate.error_codes)

    same_root_exc = bool(
        query.root_exception and candidate.root_exception and query.root_exception == candidate.root_exception
    )
    different_root_exc = bool(
        query.root_exception and candidate.root_exception and query.root_exception != candidate.root_exception
    )

    if different_root_exc and culprit_overlap == 0.0 and msg_sim < 0.5:
        return 0.0, 0.50, ""

    query_empty_anr = (
        query.is_truncated_dump and not query.culprit_frames and not query.boundary_frames
    )
    cand_empty_anr = (
        candidate.is_truncated_dump
        and not candidate.culprit_frames
        and not candidate.boundary_frames
    )
    if (query.failure_kind == "anr" or candidate.failure_kind == "anr") and (
        query_empty_anr or cand_empty_anr
    ):
        return 0.0, 0.45, ""

    score = 0.0
    reason = ""
    if top_culprit_exact:
        score = max(score, 0.94)
        reason = "matching crash stack"
    elif culprit_overlap >= 0.4:
        score = max(score, 0.80 + 0.15 * culprit_overlap)
        reason = "matching stack frames"

    if msg_sim >= 0.75:
        msg_boost = 0.88 if same_root_exc else 0.78
        if msg_boost > score:
            score = msg_boost
            reason = "same error message"
    elif msg_sim >= 0.45 and same_root_exc:
        score = max(score, 0.68)
        if not reason:
            reason = "similar error details"

    if top_boundary_exact and (same_root_exc or query.failure_kind == "anr"):
        boundary_score = 0.82 if msg_sim >= 0.4 or boundary_overlap >= 0.5 else 0.70
        if boundary_score > score:
            score = boundary_score
            reason = "matching crash trace"

    if code_overlap > 0.0:
        code_score = 0.60 + 0.25 * code_overlap
        if code_score > score:
            score = code_score
            reason = "same error code"

    divergence = 0.0
    if same_root_exc and query.is_generic_exception:
        if query.normalized_messages and candidate.normalized_messages and msg_sim < 0.20:
            divergence = max(divergence, 0.60)
        elif not msg_sim and culprit_overlap == 0.0 and boundary_overlap < 0.25:
            divergence = max(divergence, 0.55)
            if query.crash_thread and candidate.crash_thread and query.crash_thread != candidate.crash_thread:
                divergence = max(divergence, 0.65)
            if set(query.external_modules) ^ set(candidate.external_modules):
                divergence = max(divergence, 0.65)

    if (
        query.failure_kind == "anr"
        and candidate.failure_kind == "anr"
        and culprit_overlap == 0.0
        and boundary_overlap < 0.25
    ):
        divergence = max(divergence, 0.55)

    if query.error_codes and candidate.error_codes and code_overlap == 0.0 and culprit_overlap == 0.0:
        divergence = max(divergence, 0.35)

    return min(score, 1.0), divergence, reason
