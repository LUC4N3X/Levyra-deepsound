from __future__ import annotations

import argparse
import base64
import hashlib
import importlib.metadata
import os
import pathlib
import site
import sys
import sysconfig


def _script_names() -> tuple[str, ...]:
    return ("graphify.exe", "graphify") if os.name == "nt" else ("graphify",)


def _sha256_urlsafe_nopad(path: pathlib.Path) -> tuple[str, int]:
    digest = hashlib.sha256()
    size = 0
    with path.open("rb") as handle:
        while chunk := handle.read(65536):
            size += len(chunk)
            digest.update(chunk)
    encoded = base64.urlsafe_b64encode(digest.digest()).decode("ascii").rstrip("=")
    return encoded, size


def _verify_dist_script(
    site_paths: list[pathlib.Path],
    scripts_dir: pathlib.Path,
    expected_version: str,
) -> pathlib.Path | None:
    existing_sites = [str(p) for p in site_paths if p.is_dir() and not p.is_symlink()]
    if not existing_sites or not scripts_dir.is_dir() or scripts_dir.is_symlink():
        return None

    resolved_scripts_dir = scripts_dir.resolve()
    names = _script_names()

    for dist in importlib.metadata.distributions(path=existing_sites):
        if (dist.metadata.get("Name") or "").lower() != "graphifyy":
            continue
        if dist.version != expected_version:
            continue
        has_entry = any(
            ep.group == "console_scripts"
            and ep.name == "graphify"
            and ep.value.split(":", 1)[0].split(".", 1)[0] == "graphify"
            for ep in dist.entry_points
        )
        if not has_entry:
            continue

        verified: dict[str, pathlib.Path] = {}
        for recorded in dist.files or ():
            if recorded.hash is None or recorded.hash.mode != "sha256" or recorded.size is None:
                continue
            try:
                expected_size = int(recorded.size)
            except (TypeError, ValueError):
                continue
            try:
                candidate = pathlib.Path(recorded.locate())
                if candidate.is_symlink():
                    continue
                resolved_candidate = candidate.resolve()
            except OSError:
                continue
            if resolved_candidate.parent != resolved_scripts_dir or resolved_candidate.name not in names:
                continue
            if not resolved_candidate.is_file() or not os.access(resolved_candidate, os.X_OK):
                continue
            try:
                actual_hash, actual_size = _sha256_urlsafe_nopad(resolved_candidate)
            except OSError:
                continue
            if actual_size != expected_size or actual_hash != recorded.hash.value:
                continue
            verified[resolved_candidate.name] = resolved_candidate

        for name in names:
            if name in verified:
                return verified[name]
    return None


def resolve_uv_tool(uv_tools_dir: str, expected_version: str) -> pathlib.Path | None:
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


def resolve_user_pip(expected_version: str) -> pathlib.Path | None:
    user_site = site.getusersitepackages()
    scheme = "nt_user" if os.name == "nt" else "posix_user"
    scripts_dir = sysconfig.get_path("scripts", scheme)
    if not user_site or not scripts_dir:
        return None
    return _verify_dist_script([pathlib.Path(user_site)], pathlib.Path(scripts_dir), expected_version)


def resolve_managed_graphify(expected_version: str, uv_tools_dir: str = "") -> pathlib.Path | None:
    if uv_tools_dir:
        uv_tool_dir = pathlib.Path(uv_tools_dir) / "graphifyy"
        if uv_tool_dir.exists() or uv_tool_dir.is_symlink():
            return resolve_uv_tool(uv_tools_dir, expected_version)
    return resolve_user_pip(expected_version)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="Resolve and verify a managed graphify executable.")
    parser.add_argument("--version", required=True)
    parser.add_argument("--uv-tools-dir", default="")
    args = parser.parse_args(argv)

    resolved = resolve_managed_graphify(args.version, args.uv_tools_dir)
    if resolved is None:
        return 1
    print(resolved.as_posix())
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
