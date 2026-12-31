#!/usr/bin/env python3
"""Run Levyra's cross-runtime quality gate before commit, push, and CI."""

from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable, Sequence

ROOT = Path(__file__).resolve().parents[1]
ALLOWLIST_PATH = ROOT / "scripts" / "ai_quality_gate_allowlist.txt"

SENSITIVE_FILENAMES = {
    ".env",
    "local.properties",
}
SENSITIVE_SUFFIXES = {
    ".jks",
    ".keystore",
    ".key",
    ".p12",
    ".pfx",
    ".pem",
}
GENERATED_SEGMENTS = {
    ".gradle",
    ".idea",
    "build",
}
PRIVATE_KEY_MARKERS = (
    "-----BEGIN " + "OPENSSH PRIVATE KEY-----",
    "-----BEGIN " + "PRIVATE KEY-----",
    "-----BEGIN " + "RSA PRIVATE KEY-----",
)
GITHUB_TOKEN_RE = re.compile(r"(?:ghp|github_pat)_[A-Za-z0-9_]{20,}")
SECRET_ASSIGNMENT_RE = re.compile(
    r"(?i)(?<![\w])(?:api[_-]?key|client[_-]?secret|password|private[_-]?key|token)(?![\w])"
    r"\s*([:=])\s*[\"']?([^\s\"']{8,})"
)
KOTLIN_SECRET_TYPE_ANNOTATION_RE = re.compile(
    r"(?i)(?<![\w])(?:api[_-]?key|client[_-]?secret|password|private[_-]?key|token)(?![\w])"
    r"\s*:\s*(?:String|Boolean|Byte|Short|Int|Long|Float|Double|Char)\??\b"
)
SAFE_DYNAMIC_SECRET_MARKERS = (
    "${",
    "$env",
    "secrets.",
)
UNQUOTED_CODE_EXPRESSION_RE = re.compile(r"[(\[;]|->")
QUOTED_LITERAL_SOURCE_SUFFIXES = {".c", ".cc", ".cpp", ".h", ".hpp", ".java", ".kt"}
SAFE_SYNTHETIC_VALUE_RE = re.compile(
    r"(?:^|[_-])(?:dummy|example|placeholder|redacted|test)(?:[_-]|$)"
)
ROOT_GRADLE_FILES = {
    "build.gradle.kts",
    "gradle.properties",
    "settings.gradle.kts",
}
ANDROID_SOURCE_PREFIXES = ("app/", "providers/youtube/player-analysis/", "skins/")
ANDROID_PROVIDER_SOURCE = re.compile(r"^providers/[^/]+/android/")
LEVYRA_APP_PATH = "app/src/main/java/com/luc4n3x/levyra/ui/LevyraApp.kt"
LOWER_LAYER_SOURCE_RE = re.compile(
    r"^(?:app/src/(?:main|fdroid|upstream)|providers/[^/]+/android/src/main)/java/com/luc4n3x/levyra/(?:data|domain|player)/"
)
UPPER_LAYER_IMPORT_RE = re.compile(r"^import\s+com\.luc4n3x\.levyra\.(?:viewmodel|ui(?!\.i18n\.))\.")


@dataclass(frozen=True)
class ChangeKinds:
    android: bool
    desktop: bool
    extractor: bool


@dataclass(frozen=True)
class GateCommand:
    label: str
    argv: tuple[str, ...]
    timeout_seconds: int = 600


def run_capture(argv: Sequence[str]) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        argv,
        cwd=ROOT,
        check=False,
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        timeout=30,
    )


def resolve_git_ref(ref: str) -> str | None:
    result = run_capture(("git", "rev-parse", "--verify", f"{ref}^{{commit}}"))
    return result.stdout.strip() if result.returncode == 0 else None


def select_base_ref(explicit: str | None) -> tuple[str, str]:
    if explicit:
        candidates = (explicit,)
    else:
        github_base = os.environ.get("GITHUB_BASE_REF", "").strip()
        candidates = tuple(
            candidate
            for candidate in (
                f"origin/{github_base}" if github_base else "",
                os.environ.get("AI_QUALITY_BASE_REF", "").strip(),
                "origin/main",
                "origin/master",
                "main",
                "master",
                "HEAD~1",
            )
            if candidate
        )

    for candidate in candidates:
        commit = resolve_git_ref(candidate)
        if commit:
            merge_base = run_capture(("git", "merge-base", "HEAD", commit))
            if merge_base.returncode == 0 and merge_base.stdout.strip():
                return candidate, merge_base.stdout.strip()

    requested = explicit or ", ".join(candidates)
    raise RuntimeError(f"cannot resolve a quality-gate base from: {requested}")


def parse_nul_paths(output: str) -> set[str]:
    return {item.replace("\\", "/") for item in output.split("\0") if item}


def git_paths(*args: str) -> set[str]:
    result = run_capture(("git", *args, "-z"))
    if result.returncode != 0:
        raise RuntimeError(result.stderr.strip() or f"git {' '.join(args)} failed")
    return parse_nul_paths(result.stdout)


def collect_changed_files(base_commit: str) -> tuple[set[str], set[str]]:
    changed = set()
    changed.update(git_paths("diff", "--name-only", f"{base_commit}...HEAD"))
    changed.update(git_paths("diff", "--name-only", "--cached"))
    changed.update(git_paths("diff", "--name-only"))
    untracked = git_paths("ls-files", "--others", "--exclude-standard")
    changed.update(untracked)
    return changed, untracked


def read_allowlist() -> set[str]:
    if not ALLOWLIST_PATH.is_file():
        return set()
    return {
        line.strip().replace("\\", "/")
        for line in ALLOWLIST_PATH.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.lstrip().startswith("#")
    }


def classify_changes(paths: Iterable[str]) -> ChangeKinds:
    normalized = {path.replace("\\", "/") for path in paths}
    root_gradle_changed = bool(normalized & ROOT_GRADLE_FILES) or any(
        path.startswith("gradle/") for path in normalized
    )
    return ChangeKinds(
        android=root_gradle_changed
        or any(path.startswith(ANDROID_SOURCE_PREFIXES) or ANDROID_PROVIDER_SOURCE.match(path) for path in normalized),
        desktop=any(path.startswith("desktop/") for path in normalized),
        extractor=root_gradle_changed
        or any(path.startswith("providers/youtube/extractor/") for path in normalized),
    )


def forbidden_path_findings(paths: Iterable[str], allowlist: set[str]) -> list[str]:
    findings: list[str] = []
    for raw_path in sorted(paths):
        path = raw_path.replace("\\", "/")
        if path in allowlist:
            continue
        file_path = Path(path)
        lowered_parts = {part.lower() for part in file_path.parts}
        if file_path.name.lower() in SENSITIVE_FILENAMES:
            findings.append(f"sensitive local file changed: {path}")
        elif file_path.suffix.lower() in SENSITIVE_SUFFIXES:
            findings.append(f"signing/private-key file changed: {path}")
        elif lowered_parts & GENERATED_SEGMENTS:
            findings.append(f"generated or IDE output changed: {path}")
    return findings


def scan_added_lines(lines: Iterable[str], source: str) -> list[str]:
    findings: list[str] = []
    literals_need_quotes = Path(source).suffix.lower() in QUOTED_LITERAL_SOURCE_SUFFIXES
    lower_layer = LOWER_LAYER_SOURCE_RE.match(source) is not None
    for line_number, line in enumerate(lines, start=1):
        value = line.strip()
        if value.startswith(("+++", "---")):
            continue
        if value.startswith(("<<<<<<<", "=======", ">>>>>>>")):
            findings.append(f"{source}:{line_number}: unresolved conflict marker")
        if lower_layer and UPPER_LAYER_IMPORT_RE.match(value):
            findings.append(
                f"{source}: data, domain and player must not use '{value}'; "
                "pass the value in as a parameter or move the shared type to domain"
            )
        lowered = value.lower()
        for marker in PRIVATE_KEY_MARKERS:
            if marker.lower() in lowered:
                findings.append(f"{source}:{line_number}: possible secret/private key marker")
                break
        if GITHUB_TOKEN_RE.search(value):
            findings.append(f"{source}:{line_number}: possible GitHub token")
        match = SECRET_ASSIGNMENT_RE.search(value)
        if match:
            delimiter = match.group(1)
            if delimiter == ":" and KOTLIN_SECRET_TYPE_ANNOTATION_RE.search(value):
                continue
            assigned = match.group(2).lower()
            is_dynamic = any(marker in assigned for marker in SAFE_DYNAMIC_SECRET_MARKERS)
            is_synthetic = SAFE_SYNTHETIC_VALUE_RE.search(assigned) is not None
            quoted = value[match.end(1):].lstrip().startswith(("\"", "'"))
            is_code_expression = (
                literals_need_quotes
                and not quoted
                and not any(mark in value[: match.start()] for mark in "\"'")
                and UNQUOTED_CODE_EXPRESSION_RE.search(assigned) is not None
            )
            if not is_dynamic and not is_synthetic and not is_code_expression:
                findings.append(f"{source}:{line_number}: possible committed credential")
    return findings


def collect_patch(base_commit: str) -> str:
    patches: list[str] = []
    for argv in (
        ("git", "-c", "core.quotePath=false", "diff", "--unified=0", f"{base_commit}...HEAD"),
        ("git", "-c", "core.quotePath=false", "diff", "--unified=0", "--cached"),
        ("git", "-c", "core.quotePath=false", "diff", "--unified=0"),
    ):
        result = run_capture(argv)
        if result.returncode != 0:
            raise RuntimeError(result.stderr.strip() or f"{' '.join(argv)} failed")
        patches.append(result.stdout)
    return "\n".join(patches)


def scan_patch(patch: str) -> list[str]:
    findings: list[str] = []
    source = "git-diff"
    added: list[str] = []
    for line in patch.splitlines():
        if line.startswith("+++ "):
            findings.extend(scan_added_lines(added, source))
            source = line[6:] if line.startswith("+++ b/") else "git-diff"
            added = []
        elif line.startswith("+"):
            added.append(line[1:])
    findings.extend(scan_added_lines(added, source))
    return findings


def moved_into_lower_layer_findings(base_commit: str) -> list[str]:
    findings: list[str] = []
    for diff, revision in (((f"{base_commit}...HEAD",), "HEAD"), (("--cached",), "")):
        listing = run_capture(("git", "-c", "core.quotePath=false", "diff", "--name-status", "--find-renames", *diff))
        if listing.returncode != 0:
            raise RuntimeError(listing.stderr.strip() or "git diff --name-status failed")
        for row in listing.stdout.splitlines():
            status, *paths = row.split("\t")
            if status[0] not in "RC" or LOWER_LAYER_SOURCE_RE.match(paths[0]):
                continue
            if not LOWER_LAYER_SOURCE_RE.match(paths[1]):
                continue
            content = run_capture(("git", "show", f"{revision}:{paths[1]}"))
            if content.returncode != 0:
                raise RuntimeError(content.stderr.strip() or f"git show {paths[1]} failed")
            findings.extend(scan_added_lines(content.stdout.splitlines(), paths[1]))
    return findings


def scan_untracked(paths: Iterable[str], allowlist: set[str] | None = None) -> list[str]:
    findings: list[str] = []
    allowed = allowlist or set()
    for path in sorted(paths):
        if path.replace("\\", "/") in allowed:
            continue
        absolute = ROOT / path
        try:
            content = absolute.read_bytes()
        except OSError as exc:
            findings.append(f"cannot inspect untracked file {path}: {exc}")
            continue
        if b"\0" in content:
            findings.append(f"untracked binary file requires an allowlist entry: {path}")
            continue
        try:
            text = content.decode("utf-8")
        except UnicodeDecodeError:
            findings.append(f"untracked non-UTF-8 file requires an allowlist entry: {path}")
            continue
        findings.extend(scan_added_lines(text.splitlines(), path))
        for line_number, line in enumerate(text.splitlines(), start=1):
            if line.rstrip() != line:
                findings.append(f"{path}:{line_number}: trailing whitespace")
    return findings


def numstat_binary_paths(output: str) -> list[str]:
    paths: list[str] = []
    tokens = output.split("\0")
    index = 0
    while index < len(tokens):
        parts = tokens[index].split("\t", 2)
        index += 1
        if len(parts) != 3:
            continue
        path = parts[2]
        if not path and index + 1 < len(tokens):
            path = tokens[index + 1]
            index += 2
        if parts[0] == "-" and parts[1] == "-":
            paths.append(path)
    return paths


def binary_diff_findings(base_commit: str, allowlist: set[str]) -> list[str]:
    findings: list[str] = []
    for args in (
        ("diff", "--numstat", "-z", f"{base_commit}...HEAD"),
        ("diff", "--numstat", "-z", "--cached"),
        ("diff", "--numstat", "-z"),
    ):
        result = run_capture(("git", *args))
        if result.returncode != 0:
            raise RuntimeError(result.stderr.strip() or f"git {' '.join(args)} failed")
        for path in numstat_binary_paths(result.stdout):
            if path not in allowlist:
                findings.append(f"binary change requires an allowlist entry: {path}")
    return sorted(set(findings))


def levyra_app_growth_findings(numstat: str) -> list[str]:
    rows = (row.split("\t", 2) for row in numstat.splitlines())
    growth = max((int(added) - int(deleted) for added, deleted, _ in rows), default=0)
    if growth <= 0:
        return []
    return [
        f"{LEVYRA_APP_PATH} grew by {growth} line(s); put new UI in its own file and move at least "
        f"{growth} line(s) out of LevyraApp.kt in the same change"
    ]


def levyra_app_numstat(base_commit: str) -> str:
    outputs: list[str] = []
    for snapshot in (("--cached", base_commit), (base_commit,)):
        result = run_capture(("git", "diff", "--numstat", *snapshot, "--", LEVYRA_APP_PATH))
        if result.returncode != 0:
            raise RuntimeError(result.stderr.strip() or "git diff --numstat failed")
        outputs.append(result.stdout)
    return "".join(outputs)


def find_bash() -> str | None:
    discovered = shutil.which("bash")
    if discovered:
        return discovered
    if os.name == "nt":
        for candidate in (
            Path(os.environ.get("ProgramFiles", r"C:\Program Files")) / "Git/bin/bash.exe",
            Path(os.environ.get("ProgramFiles", r"C:\Program Files")) / "Git/usr/bin/bash.exe",
        ):
            if candidate.is_file():
                return str(candidate)
    return None


def find_powershell() -> str | None:
    return shutil.which("pwsh") or shutil.which("powershell")


def gradle_wrapper(directory: str = ".") -> str:
    name = "gradlew.bat" if os.name == "nt" else "gradlew"
    path = ROOT / directory / name
    return str(path)


def build_commands(
    paths: set[str], profile: str, python: str | None = None
) -> tuple[list[GateCommand], list[str]]:
    """Build the validation commands selected by changed paths and gate profile."""
    python = python or sys.executable
    kinds = classify_changes(paths)
    commands = [
        GateCommand("Validate agent configuration", (python, "scripts/validate_agent_config.py")),
        GateCommand("Validate AI efficiency", (python, "scripts/validate_ai_efficiency.py")),
        GateCommand("Validate Matt skills integration", (python, "scripts/validate_matt_skills.py")),
        GateCommand("Validate upstream Kotlin/Material skills", (python, "scripts/validate_upstream_android_skills.py")),
        GateCommand(
            "Validate claude-mem integration",
            (python, "scripts/validate_claude_mem.py"),
        ),
        GateCommand(
            "Validate F-Droid review contract",
            (python, "scripts/validate_fdroid_review_contract.py"),
        ),
        GateCommand(
            "Run repository script tests",
            (python, "-m", "unittest", "discover", "-s", "scripts/tests", "-p", "test_*.py"),
        ),
    ]
    blocked: list[str] = []

    shell_files = sorted(
        path
        for path in paths
        if path.endswith(".sh") and (ROOT / path).is_file()
    )
    if shell_files:
        bash = find_bash()
        if bash:
            commands.append(GateCommand("Check Bash syntax", (bash, "-n", *shell_files)))
            if "scripts/setup-ai.sh" in shell_files:
                commands.append(
                    GateCommand(
                        "Dry-run Unix AI setup",
                        (bash, "scripts/setup-ai.sh", "--dry-run", "--skip-hooks"),
                    )
                )
        else:
            blocked.append("Bash is required to validate changed .sh files")

    powershell_files = sorted(
        path
        for path in paths
        if path.endswith(".ps1") and (ROOT / path).is_file()
    )
    if powershell_files:
        powershell = find_powershell()
        if powershell:
            quoted_paths = ",".join(
                "'" + path.replace("'", "''") + "'" for path in powershell_files
            )
            parser = (
                f"$paths=@({quoted_paths});$failed=$false; foreach($path in $paths){{"
                "$tokens=$null;$errors=$null;"
                "[System.Management.Automation.Language.Parser]::ParseFile((Resolve-Path $path),"
                "[ref]$tokens,[ref]$errors)|Out-Null; if($errors.Count){$errors|"
                "ForEach-Object{Write-Error $_};$failed=$true}}; if($failed){exit 1}"
            )
            commands.append(
                GateCommand(
                    "Check PowerShell syntax",
                    (powershell, "-NoProfile", "-Command", parser),
                )
            )
            if "scripts/setup-ai.ps1" in powershell_files:
                commands.append(
                    GateCommand(
                        "Dry-run Windows AI setup",
                        (
                            powershell,
                            "-NoProfile",
                            "-File",
                            "scripts/setup-ai.ps1",
                            "-DryRun",
                            "-SkipHooks",
                        ),
                    )
                )
        else:
            blocked.append("PowerShell is required to validate changed .ps1 files")

    if profile == "full":
        if kinds.android:
            wrapper = gradle_wrapper()
            commands.extend(
                (
                    GateCommand(
                        "Run extraction core tests",
                        (wrapper, "-p", "providers/youtube/player-analysis", "--no-daemon", "test"),
                        timeout_seconds=600,
                    ),
                    GateCommand(
                        "Check Android runtime compatibility",
                        (python, "scripts/check_android_regex_compatibility.py"),
                    ),
                    GateCommand(
                        "Run all Android unit tests",
                        (wrapper, "--no-daemon", ":app:testDebugUnitTest"),
                        timeout_seconds=3600,
                    ),
                    GateCommand(
                        "Run Android release lint",
                        (wrapper, "--no-daemon", ":app:lintRelease", "-PlevyraFdroidBuild=true"),
                        timeout_seconds=3600,
                    ),
                    GateCommand(
                        "Compile unsigned F-Droid release",
                        (
                            wrapper,
                            "--no-daemon",
                            "--no-configuration-cache",
                            ":app:assembleRelease",
                            "-PlevyraFdroidBuild=true",
                        ),
                        timeout_seconds=3600,
                    ),
                )
            )
        if kinds.extractor:
            commands.append(
                GateCommand(
                    "Run extractor tests",
                    (
                        gradle_wrapper(),
                        "-p",
                        "providers/youtube/extractor",
                        "--no-daemon",
                        ":extractor:test",
                    ),
                    timeout_seconds=3600,
                )
            )
        if kinds.desktop:
            commands.append(
                GateCommand(
                    "Run Desktop checks and assembly",
                    (gradle_wrapper("desktop"), "-p", "desktop", "check", "assemble"),
                    timeout_seconds=3600,
                )
            )

    return commands, blocked


def run_command(command: GateCommand, dry_run: bool) -> bool:
    display = subprocess.list2cmdline(command.argv) if os.name == "nt" else " ".join(command.argv)
    print(f"\n==> {command.label}\n{display}")
    if dry_run:
        return True
    try:
        result = subprocess.run(
            command.argv,
            cwd=ROOT,
            check=False,
            timeout=command.timeout_seconds,
        )
    except subprocess.TimeoutExpired:
        print(
            f"[failed] {command.label}: timed out after {command.timeout_seconds}s",
            file=sys.stderr,
        )
        return False
    if result.returncode != 0:
        print(f"[failed] {command.label}: exit code {result.returncode}", file=sys.stderr)
        return False
    print(f"[passed] {command.label}")
    return True


def run_diff_checks(base_commit: str) -> list[str]:
    failures: list[str] = []
    for label, argv in (
        ("branch diff", ("git", "diff", "--check", f"{base_commit}...HEAD")),
        ("staged diff", ("git", "diff", "--cached", "--check")),
        ("working-tree diff", ("git", "diff", "--check")),
    ):
        try:
            result = subprocess.run(argv, cwd=ROOT, check=False, timeout=60)
        except subprocess.TimeoutExpired:
            failures.append(f"{label} timed out during git diff --check")
        else:
            if result.returncode != 0:
                failures.append(f"{label} failed git diff --check")
    return failures


def parse_args(argv: Sequence[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=("fast", "full"), default="fast")
    parser.add_argument("--base-ref", help="Git ref used to compute the complete change set")
    parser.add_argument("--dry-run", action="store_true", help="Print commands without running them")
    return parser.parse_args(argv)


def main(argv: Sequence[str] | None = None) -> int:
    args = parse_args(argv)
    try:
        base_ref, base_commit = select_base_ref(args.base_ref)
        changed, untracked = collect_changed_files(base_commit)
        allowlist = read_allowlist()
        findings = run_diff_checks(base_commit)
        findings.extend(forbidden_path_findings(changed, allowlist))
        findings.extend(binary_diff_findings(base_commit, allowlist))
        findings.extend(levyra_app_growth_findings(levyra_app_numstat(base_commit)))
        findings.extend(scan_patch(collect_patch(base_commit)))
        findings.extend(moved_into_lower_layer_findings(base_commit))
        findings.extend(scan_untracked(untracked, allowlist))
        commands, blocked = build_commands(changed, args.profile)
    except (OSError, RuntimeError, subprocess.TimeoutExpired) as exc:
        print(f"AI quality gate could not start: {exc}", file=sys.stderr)
        return 1

    print("Levyra AI Quality Gate")
    print(f"Profile: {args.profile}")
    print(f"Base: {base_ref} ({base_commit[:12]})")
    print(f"Changed files: {len(changed)}")

    if findings:
        print("\nStatic gate findings:", file=sys.stderr)
        for finding in sorted(set(findings)):
            print(f"- {finding}", file=sys.stderr)
    if blocked:
        print("\nBlocked required checks:", file=sys.stderr)
        for item in blocked:
            print(f"- {item}", file=sys.stderr)

    passed = not findings and not blocked
    if passed:
        for command in commands:
            if not run_command(command, args.dry_run):
                passed = False

    if not passed:
        print("\nAI quality gate failed.", file=sys.stderr)
        return 1

    print("\nAI quality gate passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
