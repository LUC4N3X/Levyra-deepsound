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
    r"(?m)^\s*(?:(?i:caused\s+by:)\s*)?"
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
QUOTED_PREFIX_RE = re.compile(r"^[A-Za-z]{2,16}[-_:]")
QUOTED_SHAPE_RE = re.compile(r"<str:[^>\s]+>")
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


def _quoted_placeholder(match: re.Match[str]) -> str:
    prefix = QUOTED_PREFIX_RE.match(match.group(0)[1:-1])
    return f"<str:{prefix.group(0)}>" if prefix else "<str>"


def _normalize_exception_message(raw_message: str) -> str:
    msg = raw_message.strip()
    if not msg:
        return ""
    if GENERIC_OOM_MESSAGE_RE.match(msg):
        return ""
    if GENERIC_UNCAUGHT_PROSE_RE.search(msg):
        return ""
    msg = QUOTED_DOUBLE_RE.sub(_quoted_placeholder, msg)
    msg = QUOTED_SINGLE_RE.sub(_quoted_placeholder, msg)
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


def _extract_exceptions(title: str, text: str) -> tuple[list[str], list[str], str]:
    exceptions: dict[str, None] = {}
    messages: dict[str, None] = {}
    root = ""
    for match in EXCEPTION_LINE_RE.finditer(text):
        root = _simple_exception_name(match.group(1))
        exceptions[root] = None
        message = _normalize_exception_message(match.group(2) or "")
        if message:
            messages[message] = None
    if not exceptions:
        for name in INLINE_EXCEPTION_RE.findall(f"{title}\n{text}"):
            exceptions[_simple_exception_name(name)] = None
        root = next(reversed(exceptions), "")
    return list(exceptions), list(messages), root


def _scoped_r8_frame(method: str, source: str, default_map_id: str) -> str:
    inline_map = R8_INLINE_MAP_RE.search(source)
    if inline_map:
        map_id, line_number = inline_map.groups()
        return f"r8:{map_id.lower()[:16]}:{method}:{line_number}"
    line_number = source.rpartition(":")[2] if ":" in source else ""
    if default_map_id and line_number.isdigit():
        return f"r8:{default_map_id}:{method}:{line_number}"
    return ""


class _StackFrames:
    def __init__(self) -> None:
        self.culprits: dict[str, None] = {}
        self.boundaries: dict[str, None] = {}
        self.modules: dict[str, None] = {}

    def add_java(self, method: str, source: str, app_packages: tuple[str, ...], r8_map_id: str) -> None:
        if method.startswith(PLUMBING_FRAME_PREFIXES):
            return
        if "SystemWebView" in source or method.startswith("com.google.android.gms."):
            self.modules["webview_gms"] = None

        if app_packages and method.startswith(app_packages):
            self.culprits[method] = None
        elif _is_obfuscated_class(method):
            scoped_frame = _scoped_r8_frame(method, source, r8_map_id)
            if scoped_frame:
                self.culprits[scoped_frame] = None
        elif method.startswith(FRAMEWORK_PACKAGE_PREFIXES):
            self.boundaries[method] = None
        else:
            self.culprits[method] = None

    def add_native(self, path: str, symbol_info: str, app_keywords: tuple[str, ...]) -> None:
        symbol = symbol_info.split("+", 1)[0].strip()
        if any(plumbing in symbol for plumbing in PLUMBING_NATIVE_SYMBOLS):
            return
        library = path.rsplit("/", 1)[-1]
        if library == "[redacted]" or (library in {"libc.so", "libc++.so", "libart.so"} and not symbol):
            return
        if not symbol or symbol == "???":
            if library:
                self.modules[library] = None
            return
        signature = f"native:{library}:{symbol}"
        full_path = path.casefold()
        if any(keyword in full_path for keyword in app_keywords):
            self.culprits[signature] = None
        else:
            self.boundaries[signature] = None


def _extract_frames(text: str, app_packages: tuple[str, ...], r8_map_id: str) -> _StackFrames:
    app_keywords = tuple(
        pkg.strip(".").rsplit(".", 1)[-1].casefold() for pkg in app_packages if pkg.strip(".")
    )
    frames = _StackFrames()
    for line in _filter_relevant_thread_lines(text, app_keywords):
        java_matches = JAVA_FRAME_RE.findall(line)
        if java_matches:
            for method, source in java_matches:
                frames.add_java(method, source, app_packages, r8_map_id)
            continue
        native_match = NATIVE_FRAME_RE.match(line)
        if native_match:
            frames.add_native(native_match.group(1), native_match.group(2) or "", app_keywords)
    return frames


def _extract_error_codes(text: str) -> tuple[str, ...]:
    codes = dict.fromkeys(f"http_{code}" for code in HTTP_STATUS_RE.findall(text))
    codes.update(dict.fromkeys(code.lower() for code in NAMED_ERROR_CODE_RE.findall(text)))
    if PLAYBACK_ENDED_ZERO_RE.search(text):
        codes["playback_state_ended_zero_buffer"] = None
    return tuple(codes)[:8]


def _failure_kind(title: str, text: str, subject: str, exceptions: list[str], codes: tuple[str, ...]) -> str:
    title_crash = TITLE_CRASH_TYPE_RE.search(title)
    marker = title_crash.group(1).casefold() if title_crash else ""
    lower_title = title.casefold()
    if subject or marker == "anr" or re.search(r"\banr\b", lower_title):
        return "anr"
    if marker == "nativecrash" or "nativecrash" in lower_title or "sigsegv" in text.casefold():
        return "native_crash"
    if exceptions:
        return "exception"
    return "error_code" if codes else "none"


def extract_diagnostics(
    title: str,
    diagnostic_text: str,
    prose_text: str = "",
    app_package_prefixes: tuple[str, ...] = (),
) -> DiagnosticProfile:
    combined = "\n".join(part for part in (diagnostic_text, prose_text) if part)
    map_match = R8_MAP_HEADER_RE.search(combined) or R8_INLINE_MAP_RE.search(combined)
    map_id = map_match.group(1).lower()[:16] if map_match else ""
    thread_match = CRASH_THREAD_RE.search(combined)
    thread = WORKER_SUFFIX_RE.sub("", thread_match.group(1).strip()).casefold()[:64] if thread_match else ""
    subject_match = ANR_SUBJECT_RE.search(combined)
    subject = _normalize_anr_subject(subject_match.group(1)) if subject_match else ""

    exceptions, messages, root_exception = _extract_exceptions(title, combined)
    frames = _extract_frames(combined, app_package_prefixes, map_id)
    codes = _extract_error_codes(combined)

    return DiagnosticProfile(
        failure_kind=_failure_kind(title, combined, subject, exceptions, codes),
        exception_types=tuple(exceptions[:6]),
        root_exception=root_exception,
        is_generic_exception=root_exception in GENERIC_EXCEPTION_SIMPLE_NAMES,
        normalized_messages=tuple(messages[:4]),
        culprit_frames=tuple(frames.culprits)[:10],
        boundary_frames=tuple(frames.boundaries)[:8],
        external_modules=tuple(frames.modules)[:6],
        error_codes=codes,
        anr_subject=subject,
        crash_thread=thread,
        r8_map_id=map_id,
        is_truncated_dump=TRUNCATED_MARKER_RE.search(combined) is not None,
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
        shapes_l = set(QUOTED_SHAPE_RE.findall(msg_l))
        for msg_r in right:
            words_r = {w for w in msg_r.split() if len(w) >= 3 and not w.startswith("<")}
            if not words_r:
                continue
            shapes_r = set(QUOTED_SHAPE_RE.findall(msg_r))
            if shapes_l and shapes_r and not shapes_l & shapes_r:
                continue
            overlap = len(words_l & words_r) / len(words_l | words_r)
            if overlap > best:
                best = overlap
    return best


def _same_first(left: tuple[str, ...], right: tuple[str, ...]) -> bool:
    return bool(left and right and left[0] == right[0])


def _is_empty_truncated_dump(profile: DiagnosticProfile) -> bool:
    return profile.is_truncated_dump and not profile.culprit_frames and not profile.boundary_frames


def _matching_signal(
    query: DiagnosticProfile,
    candidate: DiagnosticProfile,
    same_root: bool,
    culprit_overlap: float,
    boundary_overlap: float,
    message_similarity: float,
    code_overlap: float,
) -> tuple[float, str]:
    signals: list[tuple[float, str]] = [(0.0, "")]
    if _same_first(query.culprit_frames, candidate.culprit_frames):
        signals.append((0.94, "matching crash stack"))
    elif culprit_overlap >= 0.4:
        signals.append((0.80 + 0.15 * culprit_overlap, "matching stack frames"))

    if message_similarity >= 0.75:
        signals.append((0.88 if same_root else 0.78, "same error message"))
    elif message_similarity >= 0.45 and same_root:
        signals.append((0.68, "similar error details"))

    if _same_first(query.boundary_frames, candidate.boundary_frames) and (
        same_root or query.failure_kind == "anr"
    ):
        score = 0.82 if message_similarity >= 0.4 or boundary_overlap >= 0.5 else 0.70
        signals.append((score, "matching crash trace"))

    if code_overlap > 0.0:
        signals.append((0.60 + 0.25 * code_overlap, "same error code"))
    return max(signals, key=lambda signal: signal[0])


def _generic_exception_penalty(
    query: DiagnosticProfile,
    candidate: DiagnosticProfile,
    culprit_overlap: float,
    boundary_overlap: float,
    message_similarity: float,
) -> float:
    if query.normalized_messages and candidate.normalized_messages and message_similarity < 0.20:
        return 0.60
    if message_similarity or culprit_overlap or boundary_overlap >= 0.25:
        return 0.0
    different_threads = (
        query.crash_thread and candidate.crash_thread and query.crash_thread != candidate.crash_thread
    )
    different_modules = set(query.external_modules) != set(candidate.external_modules)
    return 0.65 if different_threads or different_modules else 0.55


def _cause_divergence(
    query: DiagnosticProfile,
    candidate: DiagnosticProfile,
    same_root: bool,
    culprit_overlap: float,
    boundary_overlap: float,
    message_similarity: float,
    code_overlap: float,
) -> float:
    if same_root and query.is_generic_exception:
        penalty = _generic_exception_penalty(
            query, candidate, culprit_overlap, boundary_overlap, message_similarity
        )
        if penalty:
            return penalty
    if (
        query.failure_kind == candidate.failure_kind == "anr"
        and not culprit_overlap
        and boundary_overlap < 0.25
    ):
        return 0.55
    if query.error_codes and candidate.error_codes and not code_overlap and not culprit_overlap:
        return 0.35
    return 0.0


def compare_diagnostics(
    query: DiagnosticProfile,
    candidate: DiagnosticProfile,
) -> tuple[float, float, str]:
    """Return (diagnostic_similarity, cause_divergence_penalty, reason_label)."""
    if not query.has_structured_signal and not candidate.has_structured_signal:
        return 0.0, 0.0, ""

    failure_kinds = {query.failure_kind, candidate.failure_kind}
    if "none" not in failure_kinds and len(failure_kinds) > 1:
        return 0.0, 0.45, ""

    culprit_overlap = _jaccard(query.culprit_frames, candidate.culprit_frames)
    both_have_roots = bool(query.root_exception and candidate.root_exception)
    same_root = both_have_roots and query.root_exception == candidate.root_exception
    if both_have_roots and not same_root and not culprit_overlap:
        return 0.0, 0.50, ""
    if "anr" in failure_kinds and (_is_empty_truncated_dump(query) or _is_empty_truncated_dump(candidate)):
        return 0.0, 0.45, ""

    boundary_overlap = _jaccard(query.boundary_frames, candidate.boundary_frames)
    message_similarity = _message_similarity(query.normalized_messages, candidate.normalized_messages)
    code_overlap = _jaccard(query.error_codes, candidate.error_codes)
    score, reason = _matching_signal(
        query, candidate, same_root, culprit_overlap, boundary_overlap, message_similarity, code_overlap
    )
    divergence = _cause_divergence(
        query, candidate, same_root, culprit_overlap, boundary_overlap, message_similarity, code_overlap
    )
    return score, divergence, reason
