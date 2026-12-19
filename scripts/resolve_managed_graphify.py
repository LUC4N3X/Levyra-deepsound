from __future__ import annotations

import argparse
import base64
import hashlib
import hmac
import importlib.metadata
import os
import pathlib
import site
import subprocess
import sys
import sysconfig

ALLOWED_RUN_SUBCOMMANDS = frozenset({"query", "explain", "path", "section", "update"})


def _script_names() -> tuple[str, ...]:
    return ("graphify.exe", "graphify") if os.name == "nt" else ("graphify",)


def _hash_file(path: pathlib.Path) -> tuple[str, str, int]:
    digest = hashlib.sha256()
    size = 0
    with path.open("rb") as handle:
        while chunk := handle.read(65536):
            size += len(chunk)
            digest.update(chunk)
    raw = digest.digest()
    encoded = base64.urlsafe_b64encode(raw).decode("ascii").rstrip("=")
    return encoded, raw.hex(), size


def _has_graphify_entry_point(dist: importlib.metadata.Distribution) -> bool:
    for ep in dist.entry_points:
        module = ep.value.split(":", 1)[0].split(".", 1)[0]
        if ep.group == "console_scripts" and ep.name == "graphify" and module == "graphify":
            return True
    return False


def _resolve_recorded_path(
    recorded: importlib.metadata.PackagePath,
    resolved_scripts_dir: pathlib.Path,
    names: tuple[str, ...],
) -> pathlib.Path | None:
    if recorded.hash is None or recorded.hash.mode != "sha256" or recorded.size is None:
        return None
    try:
        candidate = pathlib.Path(recorded.locate())
        if candidate.is_symlink():
            return None
        resolved_candidate = candidate.resolve()
    except OSError:
        return None
    if resolved_candidate.parent != resolved_scripts_dir or resolved_candidate.name not in names:
        return None
    if not resolved_candidate.is_file() or not os.access(resolved_candidate, os.X_OK):
        return None
    return resolved_candidate


def _match_recorded_file(recorded: importlib.metadata.PackagePath, path: pathlib.Path) -> str | None:
    try:
        expected_size = int(recorded.size)
        actual_b64, actual_hex, actual_size = _hash_file(path)
    except (TypeError, ValueError, OSError):
        return None
    if actual_size != expected_size or not hmac.compare_digest(actual_b64, recorded.hash.value):
        return None
    return actual_hex


def _verify_dist_script(
    site_paths: list[pathlib.Path],
    scripts_dir: pathlib.Path,
    expected_version: str,
) -> tuple[pathlib.Path, str] | None:
    existing_sites = [str(p) for p in site_paths if p.is_dir() and not p.is_symlink()]
    if not existing_sites or not scripts_dir.is_dir() or scripts_dir.is_symlink():
        return None

    resolved_scripts_dir = scripts_dir.resolve()
    names = _script_names()

    for dist in importlib.metadata.distributions(path=existing_sites):
        if (dist.metadata.get("Name") or "").lower() != "graphifyy" or dist.version != expected_version:
            continue
        if not _has_graphify_entry_point(dist):
            continue
        verified: dict[str, tuple[pathlib.Path, str]] = {}
        for recorded in dist.files or ():
            matched = _resolve_recorded_path(recorded, resolved_scripts_dir, names)
            if matched is None:
                continue
            hex_digest = _match_recorded_file(recorded, matched)
            if hex_digest is not None:
                verified[matched.name] = (matched, hex_digest)
        for name in names:
            if name in verified:
                return verified[name]
    return None


def resolve_uv_tool(uv_tools_dir: str, expected_version: str) -> tuple[pathlib.Path, str] | None:
    tool_dir = pathlib.Path(uv_tools_dir) / "graphifyy"
    if not tool_dir.is_dir() or tool_dir.is_symlink():
        return None
    posix_sites = sorted((tool_dir / "lib").glob("python*/site-packages"))
    for site_paths, scripts_dir in (
        ([tool_dir / "Lib" / "site-packages"], tool_dir / "Scripts"),
        (posix_sites, tool_dir / "bin"),
    ):
        found = _verify_dist_script(site_paths, scripts_dir, expected_version)
        if found is not None:
            return found
    return None


def resolve_user_pip(expected_version: str) -> tuple[pathlib.Path, str] | None:
    user_site = site.getusersitepackages()
    scheme = "nt_user" if os.name == "nt" else "posix_user"
    scripts_dir = sysconfig.get_path("scripts", scheme)
    if not user_site or not scripts_dir:
        return None
    return _verify_dist_script([pathlib.Path(user_site)], pathlib.Path(scripts_dir), expected_version)


def resolve_managed_graphify(expected_version: str, uv_tools_dir: str = "") -> tuple[pathlib.Path, str] | None:
    if uv_tools_dir:
        uv_tool_dir = pathlib.Path(uv_tools_dir) / "graphifyy"
        if uv_tool_dir.exists() or uv_tool_dir.is_symlink():
            return resolve_uv_tool(uv_tools_dir, expected_version)
    return resolve_user_pip(expected_version)


def _trust_file_path() -> pathlib.Path:
    config_root = os.environ.get("XDG_CONFIG_HOME")
    base = pathlib.Path(config_root) if config_root else pathlib.Path.home() / ".config"
    return base / "levyra" / "graphify.trusted"


def _parse_trust_line(line: str) -> tuple[str, pathlib.Path] | None:
    if "  " not in line:
        return None
    expected_hash, target_str = line.split("  ", 1)
    if len(expected_hash) != 64 or any(c not in "0123456789abcdef" for c in expected_hash) or not target_str:
        return None
    return expected_hash, pathlib.Path(target_str)


def _load_verified_trusted_launcher() -> tuple[pathlib.Path | None, str]:
    trust_file = _trust_file_path()
    if trust_file.is_symlink() or not trust_file.is_file():
        return None, "graphify: trusted executable not configured. Offer ./scripts/setup-ai.sh after user approval and use bounded native search."
    try:
        lines = trust_file.read_text(encoding="utf-8").splitlines()
    except OSError:
        return None, "graphify: trusted executable check failed. Offer ./scripts/setup-ai.sh after user approval to re-pin it, and use bounded native search."
    parsed = _parse_trust_line(lines[0].rstrip("\r")) if lines else None
    if parsed is None:
        return None, "graphify: trusted executable check failed. Offer ./scripts/setup-ai.sh after user approval to re-pin it, and use bounded native search."
    expected_hash, target = parsed
    if target.is_symlink() or not target.is_file() or not os.access(target, os.X_OK):
        return None, "graphify: trusted executable check failed. Offer ./scripts/setup-ai.sh after user approval to re-pin it, and use bounded native search."
    try:
        _, actual_hash, _ = _hash_file(target)
    except OSError:
        return None, "graphify: trusted executable check failed. Offer ./scripts/setup-ai.sh after user approval to re-pin it, and use bounded native search."
    if not hmac.compare_digest(actual_hash, expected_hash):
        return None, "graphify: trusted executable check failed. Offer ./scripts/setup-ai.sh after user approval to re-pin it, and use bounded native search."
    return target, ""


def run_trusted_graphify(run_args: list[str]) -> int:
    command = run_args[1:] if run_args and run_args[0] == "--" else run_args
    if not command or command[0] not in ALLOWED_RUN_SUBCOMMANDS:
        allowed = ", ".join(sorted(ALLOWED_RUN_SUBCOMMANDS))
        print(f"graphify: unsupported or missing subcommand; allowed: {allowed}", file=sys.stderr)
        return 2
    target, error = _load_verified_trusted_launcher()
    if target is None:
        print(error, file=sys.stderr)
        return 1
    env = os.environ.copy()
    env["GRAPHIFY_BACKEND"] = "none"
    return subprocess.run([str(target), *command], env=env, check=False).returncode


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Resolve, verify, or run a managed graphify executable.")
    parser.add_argument("--version", default="")
    parser.add_argument("--uv-tools-dir", default="")
    parser.add_argument("--format", choices=("path", "trust"), default="path")
    parser.add_argument("--run", action="store_true")
    parser.add_argument("run_args", nargs=argparse.REMAINDER)
    args = parser.parse_args(argv)

    if args.run:
        return run_trusted_graphify(args.run_args)
    if not args.version:
        parser.error("--version is required unless --run is passed")

    resolved = resolve_managed_graphify(args.version, args.uv_tools_dir)
    if resolved is None:
        return 1
    path, hex_digest = resolved
    if args.format == "trust":
        print(f"{hex_digest}  {path.as_posix()}")
    else:
        print(path.as_posix())
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
