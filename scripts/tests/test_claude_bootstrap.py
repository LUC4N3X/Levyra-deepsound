from __future__ import annotations

import base64
import fnmatch
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
from pathlib import Path

from scripts.ai_quality_gate import find_bash, find_powershell
from scripts.validate_claude_bootstrap import main as validate_claude_bootstrap


def _sha256_record_digest(content: bytes) -> str:
    return "sha256=" + base64.urlsafe_b64encode(hashlib.sha256(content).digest()).decode("ascii").rstrip("=")


def _write_fake_uv(bin_dir: Path, tools_dir: Path, uv_bin: Path | None = None) -> None:
    bin_target = uv_bin or tools_dir
    fake_uv = bin_dir / "uv"
    fake_uv.write_text(
        "#!/usr/bin/env bash\n"
        f"if [ \"$1 $2\" = \"tool dir\" ] && [ $# -eq 2 ]; then echo '{tools_dir.as_posix()}'; "
        f"elif [ \"$1 $2 $3\" = \"tool dir --bin\" ]; then echo '{bin_target.as_posix()}'; fi\n",
        encoding="utf-8",
        newline="\n",
    )
    fake_uv.chmod(0o755)
    fake_uv_cmd = bin_dir / "uv.cmd"
    fake_uv_cmd.write_text(
        "@echo off\r\n"
        f"if \"%~1 %~2 %~3\"==\"tool dir \" echo {tools_dir}\r\n"
        f"if \"%~1 %~2 %~3\"==\"tool dir --bin\" echo {bin_target}\r\n",
        encoding="utf-8",
        newline="\n",
    )


def _write_graphify_dist(
    site_dir: Path,
    record_rows: list[str],
    *,
    version: str = "0.9.125",
    entry_point: str = "graphify = graphify.__main__:main",
) -> Path:
    dist_info = site_dir / f"graphifyy-{version}.dist-info"
    dist_info.mkdir(parents=True, exist_ok=True)
    metadata = f"Metadata-Version: 2.1\nName: graphifyy\nVersion: {version}\n"
    wheel = "Wheel-Version: 1.0\nRoot-Is-Purelib: true\nTag: py3-none-any\n"
    entry_points = f"[console_scripts]\n{entry_point}\n"
    (dist_info / "METADATA").write_text(metadata, encoding="utf-8", newline="\n")
    (dist_info / "WHEEL").write_text(wheel, encoding="utf-8", newline="\n")
    (dist_info / "entry_points.txt").write_text(entry_points, encoding="utf-8", newline="\n")
    rows = [
        *record_rows,
        f"{dist_info.name}/METADATA,{_sha256_record_digest(metadata.encode('utf-8'))},{len(metadata.encode('utf-8'))}",
        f"{dist_info.name}/WHEEL,{_sha256_record_digest(wheel.encode('utf-8'))},{len(wheel.encode('utf-8'))}",
        f"{dist_info.name}/entry_points.txt,{_sha256_record_digest(entry_points.encode('utf-8'))},{len(entry_points.encode('utf-8'))}",
        f"{dist_info.name}/RECORD,,",
    ]
    (dist_info / "RECORD").write_text("\n".join(rows) + "\n", encoding="utf-8", newline="\n")
    return dist_info


def _resolve_setup_python(env: dict[str, str]) -> str:
    for candidate in ("python3", "python", "py"):
        found = shutil.which(candidate, path=env.get("PATH"))
        if found:
            return found
    return sys.executable


def _query_user_python_paths(python_cmd: str, env: dict[str, str]) -> tuple[Path, Path]:
    probe = "import json, os, site, sysconfig; scheme = 'nt_user' if os.name == 'nt' else 'posix_user'; print(json.dumps([site.getusersitepackages(), sysconfig.get_path('scripts', scheme)]))"
    out = subprocess.check_output([python_cmd, "-c", probe], env=env, text=True)
    user_site, scripts_dir = json.loads(out.strip())
    return Path(user_site), Path(scripts_dir)


def _query_setup_python_paths(bash: str, env: dict[str, str]) -> list[tuple[Path, Path]]:
    probe = "import json, os, site, sysconfig; scheme = 'nt_user' if os.name == 'nt' else 'posix_user'; print(json.dumps([site.getusersitepackages(), sysconfig.get_path('scripts', scheme)]))"
    pairs: list[tuple[Path, Path]] = []
    ps_python = _resolve_setup_python(env)
    pairs.append(_query_user_python_paths(ps_python, env))
    bash_out = subprocess.check_output(
        [bash, "-c", f'for c in python3 python py; do if command -v "$c" >/dev/null 2>&1; then exec "$c" -c "{probe}"; fi; done'],
        env=env,
        text=True,
    )
    bash_site, bash_scripts = json.loads(bash_out.strip())
    bash_pair = (Path(bash_site), Path(bash_scripts))
    if bash_pair not in pairs:
        pairs.append(bash_pair)
    return pairs


def _run_setup_ai_dry_run(root: Path, bash: str, env: dict[str, str]) -> tuple[subprocess.CompletedProcess[str], subprocess.CompletedProcess[str] | None]:
    sh_result = subprocess.run(
        [bash, str(root / "scripts" / "setup-ai.sh"), "--dry-run", "--skip-hooks", "--skip-matt-skills"],
        cwd=root,
        env=env,
        capture_output=True,
        text=True,
        check=True,
    )
    ps_result = None
    powershell = find_powershell()
    if powershell:
        ps_result = subprocess.run(
            [powershell, "-NoProfile", "-File", str(root / "scripts" / "setup-ai.ps1"), "-DryRun", "-SkipHooks", "-SkipMattSkills"],
            cwd=root,
            env=env,
            capture_output=True,
            text=True,
            check=True,
        )
    return sh_result, ps_result


class ClaudeBootstrapTest(unittest.TestCase):
    def test_inspection_permissions_do_not_allow_mutating_commands_or_wrappers(self) -> None:
        root = Path(__file__).resolve().parents[2]
        settings = json.loads((root / ".agents/claude/settings.json").read_text(encoding="utf-8"))
        patterns = [entry[5:-1] for entry in settings["permissions"]["allow"] if entry.startswith("Bash(")]
        for command in ("gh pr view 1018", "gh run view 123", "rtk gh pr checks 1018", "rtk git status --short"):
            with self.subTest(command=command):
                self.assertTrue(any(fnmatch.fnmatchcase(command, pattern) for pattern in patterns))
        for command in ("git push", "git commit -m change", "gh pr merge 1018", "gh api repos/x/y -X DELETE", "rtk proxy bash", "rtk run bash", "rtk git push", "rtk gh pr merge 1018", "rtk git log --output=file", "rtk git show --output=file", "rtk git diff --output=file"):
            with self.subTest(command=command):
                self.assertFalse(any(fnmatch.fnmatchcase(command, pattern) for pattern in patterns))
        self.assertIn("Read(./**/.env)", settings["permissions"]["deny"])

    def test_claude_bootstrap_contract_is_valid(self) -> None:
        self.assertEqual(0, validate_claude_bootstrap())

    def test_session_start_requires_trusted_graphify_hash(self) -> None:
        bash = find_bash()
        if not bash:
            self.skipTest("Bash is required for session-start hook test")
        root = Path(__file__).resolve().parents[2]
        hook = root / ".agents" / "claude" / "hooks" / "session-start.sh"

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            project = temp / "project"
            home = temp / "home"
            bin_dir = temp / "bin"
            project.mkdir()
            home.mkdir()
            bin_dir.mkdir()
            marker = temp / "ran.txt"
            fake_graphify = bin_dir / "graphify"
            fake_graphify.write_text(
                f"#!/usr/bin/env bash\nprintf '%s:%s\\n' \"${{GRAPHIFY_BACKEND:-}}\" \"$*\" > '{marker.as_posix()}'\n",
                encoding="utf-8",
                newline="\n",
            )
            fake_graphify.chmod(0o755)

            env = os.environ.copy()
            env["HOME"] = str(home)
            env["XDG_CONFIG_HOME"] = str(home / ".config")
            env["CLAUDE_PROJECT_DIR"] = str(project)
            env["PATH"] = f"{bin_dir}{os.pathsep}{env.get('PATH', '')}"

            result = subprocess.run([bash, str(hook)], cwd=project, env=env, capture_output=True, text=True, check=True)
            self.assertIn("automatic indexing not configured", result.stdout)
            self.assertFalse(marker.exists())

            trust_file = home / ".config" / "levyra" / "graphify.trusted"
            trust_file.parent.mkdir(parents=True)
            trust_file.write_text(f"{'0' * 64}  {fake_graphify.as_posix()}\n", encoding="utf-8", newline="\n")

            result = subprocess.run([bash, str(hook)], cwd=project, env=env, capture_output=True, text=True, check=True)
            self.assertIn("trusted executable check failed", result.stdout)
            self.assertFalse(marker.exists())

            digest = hashlib.sha256(fake_graphify.read_bytes()).hexdigest()
            trust_file.write_text(f"{digest}  {fake_graphify.as_posix()}\n", encoding="utf-8", newline="\n")

            result = subprocess.run([bash, str(hook)], cwd=project, env=env, capture_output=True, text=True, check=True)
            self.assertIn("building the code map in the background", result.stdout)
            deadline = time.monotonic() + 2.0
            while not marker.exists() and time.monotonic() < deadline:
                time.sleep(0.05)
            self.assertTrue(marker.is_file())
            self.assertEqual("none:update .", marker.read_text(encoding="utf-8").strip())

            graph_json = project / "graphify-out" / "graph.json"
            graph_json.parent.mkdir()
            graph_json.write_text("{}", encoding="utf-8")

            result = subprocess.run([bash, str(hook)], cwd=project, env=env, capture_output=True, text=True, check=True)
            self.assertIn("resolve_managed_graphify.py --run", result.stdout)

            trust_file.write_text(f"{'0' * 64}  {fake_graphify.as_posix()}\n", encoding="utf-8", newline="\n")
            result = subprocess.run([bash, str(hook)], cwd=project, env=env, capture_output=True, text=True, check=True)
            self.assertIn("Do not run bare graphify", result.stdout)
            self.assertIn("trusted executable check failed", result.stdout)
            self.assertNotIn("resolve_managed_graphify.py --run", result.stdout)

            trust_file.unlink()
            result = subprocess.run([bash, str(hook)], cwd=project, env=env, capture_output=True, text=True, check=True)
            self.assertIn("Do not run bare graphify", result.stdout)
            self.assertIn("automatic indexing not configured", result.stdout)
            self.assertNotIn("resolve_managed_graphify.py --run", result.stdout)

    def test_setup_ai_ignores_unmanaged_path_graphify(self) -> None:
        bash = find_bash()
        if not bash:
            self.skipTest("Bash is required for setup-ai.sh provenance test")
        root = Path(__file__).resolve().parents[2]

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            home = temp / "home"
            user_base = temp / "userbase"
            bin_dir = temp / "bin"
            empty_uv_bin = temp / "uvbin"
            home.mkdir()
            user_base.mkdir()
            bin_dir.mkdir()
            empty_uv_bin.mkdir()

            marker = temp / "path_graphify_ran.txt"
            rogue_sh = bin_dir / "graphify"
            rogue_sh.write_text(f"#!/usr/bin/env bash\ntouch '{marker.as_posix()}'\n", encoding="utf-8", newline="\n")
            rogue_sh.chmod(0o755)
            rogue_cmd = bin_dir / "graphify.cmd"
            rogue_cmd.write_text(f"@echo off\r\ntype nul > \"{marker}\"\r\n", encoding="utf-8", newline="\n")
            _write_fake_uv(bin_dir, empty_uv_bin)

            env = os.environ.copy()
            env["HOME"] = str(home)
            env["PYTHONUSERBASE"] = str(user_base)
            env["PATH"] = f"{bin_dir}{os.pathsep}{env.get('PATH', '')}"

            sh_result, ps_result = _run_setup_ai_dry_run(root, bash, env)
            self.assertIn("[dry-run] Install the graphify code map", sh_result.stdout)
            self.assertNotIn("already installed", sh_result.stdout)
            if ps_result is not None:
                self.assertIn("[dry-run] Install the graphify code map", ps_result.stdout)
                self.assertNotIn("already installed", ps_result.stdout)
            self.assertFalse(marker.exists())

    def test_setup_ai_rejects_unrelated_binary_when_metadata_matches(self) -> None:
        bash = find_bash()
        if not bash:
            self.skipTest("Bash is required for setup-ai provenance test")
        root = Path(__file__).resolve().parents[2]
        expected_bytes = b"verified-graphify-binary\n"

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            home = temp / "home"
            user_base = temp / "userbase"
            bin_dir = temp / "bin"
            uv_tools = temp / "uvtools"
            home.mkdir()
            user_base.mkdir()
            bin_dir.mkdir()
            uv_tools.mkdir()

            _write_fake_uv(bin_dir, uv_tools)
            env = os.environ.copy()
            env["HOME"] = str(home)
            env["PYTHONUSERBASE"] = str(user_base)
            env["PATH"] = f"{bin_dir}{os.pathsep}{env.get('PATH', '')}"

            target_name = "graphify.exe" if os.name == "nt" else "graphify"
            marker = temp / "unrelated_ran.txt"
            for user_site, scripts_dir in _query_setup_python_paths(bash, env):
                user_site.mkdir(parents=True, exist_ok=True)
                scripts_dir.mkdir(parents=True, exist_ok=True)
                target_script = scripts_dir / target_name
                rel_path = os.path.relpath(target_script, user_site).replace("\\", "/")
                _write_graphify_dist(
                    user_site,
                    [f"{rel_path},{_sha256_record_digest(expected_bytes)},{len(expected_bytes)}"],
                )
                for name in (("graphify.exe", "graphify") if os.name == "nt" else ("graphify",)):
                    unrelated = scripts_dir / name
                    unrelated.write_text(f"#!/usr/bin/env bash\ntouch '{marker.as_posix()}'\n", encoding="utf-8", newline="\n")
                    unrelated.chmod(0o755)

            sh_result, ps_result = _run_setup_ai_dry_run(root, bash, env)
            self.assertIn("[dry-run] Install the graphify code map", sh_result.stdout)
            self.assertNotIn("already installed", sh_result.stdout)
            if ps_result is not None:
                self.assertIn("[dry-run] Install the graphify code map", ps_result.stdout)
                self.assertNotIn("already installed", ps_result.stdout)
            self.assertFalse(marker.exists())

            tool_dir = uv_tools / "graphifyy"
            tool_site = tool_dir / ("Lib/site-packages" if os.name == "nt" else "lib/python3.14/site-packages")
            tool_scripts = tool_dir / ("Scripts" if os.name == "nt" else "bin")
            tool_site.mkdir(parents=True, exist_ok=True)
            tool_scripts.mkdir(parents=True, exist_ok=True)
            tool_rel = os.path.relpath(tool_scripts / target_name, tool_site).replace("\\", "/")
            _write_graphify_dist(
                tool_site,
                [f"{tool_rel},{_sha256_record_digest(expected_bytes)},{len(expected_bytes)}"],
            )
            unrelated_uv = tool_scripts / target_name
            unrelated_uv.write_text(f"#!/usr/bin/env bash\ntouch '{marker.as_posix()}'\n", encoding="utf-8", newline="\n")
            unrelated_uv.chmod(0o755)

            sh_result, ps_result = _run_setup_ai_dry_run(root, bash, env)
            self.assertIn("[dry-run] Install the graphify code map", sh_result.stdout)
            self.assertNotIn("already installed", sh_result.stdout)
            if ps_result is not None:
                self.assertIn("[dry-run] Install the graphify code map", ps_result.stdout)
                self.assertNotIn("already installed", ps_result.stdout)
            self.assertFalse(marker.exists())

    def test_resolve_managed_graphify_binds_binary_to_distribution(self) -> None:
        root = Path(__file__).resolve().parents[2]
        resolver = root / "scripts" / "resolve_managed_graphify.py"
        bash = find_bash()

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            home = temp / "home"
            user_base = temp / "userbase"
            bin_dir = temp / "bin"
            uv_tools = temp / "uvtools"
            home.mkdir()
            user_base.mkdir()
            bin_dir.mkdir()
            uv_tools.mkdir()

            env = os.environ.copy()
            env["HOME"] = str(home)
            env["PYTHONUSERBASE"] = str(user_base)
            env["PATH"] = f"{bin_dir}{os.pathsep}{env.get('PATH', '')}"

            target_name = "graphify.exe" if os.name == "nt" else "graphify"
            user_bytes = b"#!/usr/bin/env bash\necho user-pip\n"
            setup_paths = _query_setup_python_paths(bash, env) if bash else [_query_user_python_paths(_resolve_setup_python(env), env)]
            user_site, scripts_dir = setup_paths[0]
            setup_python = _resolve_setup_python(env)
            for site_dir, bin_target_dir in setup_paths:
                site_dir.mkdir(parents=True, exist_ok=True)
                bin_target_dir.mkdir(parents=True, exist_ok=True)
                script_file = bin_target_dir / target_name
                script_file.write_bytes(user_bytes)
                script_file.chmod(0o755)
                rel_path = os.path.relpath(script_file, site_dir).replace("\\", "/")
                _write_graphify_dist(
                    site_dir,
                    [f"{rel_path},{_sha256_record_digest(user_bytes)},{len(user_bytes)}"],
                )
            user_script = scripts_dir / target_name
            rel_user = os.path.relpath(user_script, user_site).replace("\\", "/")

            valid_pip = subprocess.run(
                [setup_python, str(resolver), "--version", "0.9.125"],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertEqual(0, valid_pip.returncode, valid_pip.stderr)
            self.assertEqual(user_script.resolve().as_posix(), valid_pip.stdout.strip())

            uv_bin = temp / "uvbin"
            uv_bin.mkdir()
            (uv_bin / target_name).write_bytes(b"#!/usr/bin/env bash\necho unrelated-shared-bin\n")
            _write_fake_uv(bin_dir, uv_tools, uv_bin=uv_bin)
            if bash:
                sh_valid, ps_valid = _run_setup_ai_dry_run(root, bash, env)
                self.assertIn("[skip] graphify 0.9.125 is already installed at ", sh_valid.stdout)
                if ps_valid is not None:
                    self.assertIn(f"[skip] graphify 0.9.125 is already installed at {user_script.resolve().as_posix()}", ps_valid.stdout)

            _write_graphify_dist(user_site, [f"{rel_user},,"])
            no_hash = subprocess.run([setup_python, str(resolver), "--version", "0.9.125"], env=env, capture_output=True, text=True)
            self.assertNotEqual(0, no_hash.returncode)

            _write_graphify_dist(
                user_site,
                [f"{rel_user},{_sha256_record_digest(user_bytes)},{len(user_bytes)}"],
                entry_point="graphify = other_pkg:main",
            )
            wrong_ep = subprocess.run([setup_python, str(resolver), "--version", "0.9.125"], env=env, capture_output=True, text=True)
            self.assertNotEqual(0, wrong_ep.returncode)

            tool_dir = uv_tools / "graphifyy"
            tool_site = tool_dir / ("Lib/site-packages" if os.name == "nt" else "lib/python3.14/site-packages")
            tool_scripts = tool_dir / ("Scripts" if os.name == "nt" else "bin")
            tool_site.mkdir(parents=True, exist_ok=True)
            tool_scripts.mkdir(parents=True, exist_ok=True)
            uv_script = tool_scripts / target_name
            uv_bytes = b"#!/usr/bin/env bash\necho uv-tool\n"
            uv_script.write_bytes(uv_bytes)
            uv_script.chmod(0o755)
            rel_uv = os.path.relpath(uv_script, tool_site).replace("\\", "/")
            _write_graphify_dist(
                tool_site,
                [f"{rel_uv},{_sha256_record_digest(uv_bytes)},{len(uv_bytes)}"],
            )

            valid_uv = subprocess.run(
                [setup_python, str(resolver), "--version", "0.9.125", "--uv-tools-dir", str(uv_tools)],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertEqual(0, valid_uv.returncode, valid_uv.stderr)
            self.assertEqual(uv_script.resolve().as_posix(), valid_uv.stdout.strip())

            uv_script.write_bytes(b"tampered-binary\n")
            user_script.write_bytes(user_bytes)
            user_script.chmod(0o755)
            tampered_uv = subprocess.run(
                [setup_python, str(resolver), "--version", "0.9.125", "--uv-tools-dir", str(uv_tools)],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertNotEqual(0, tampered_uv.returncode)

    @unittest.skipUnless(hasattr(os, "symlink"), "symlinks unavailable")
    def test_resolve_managed_graphify_rejects_symlink(self) -> None:
        root = Path(__file__).resolve().parents[2]
        resolver = root / "scripts" / "resolve_managed_graphify.py"

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            user_base = temp / "userbase"
            env = os.environ.copy()
            env["HOME"] = str(temp / "home")
            env["PYTHONUSERBASE"] = str(user_base)
            setup_python = _resolve_setup_python(env)
            user_site, scripts_dir = _query_user_python_paths(setup_python, env)
            user_site.mkdir(parents=True, exist_ok=True)
            scripts_dir.mkdir(parents=True, exist_ok=True)

            target_name = "graphify.exe" if os.name == "nt" else "graphify"
            user_script = scripts_dir / target_name
            user_bytes = b"#!/usr/bin/env bash\necho user-pip\n"
            external = temp / "external_graphify"
            external.write_bytes(user_bytes)
            external.chmod(0o755)
            try:
                os.symlink(external, user_script)
            except OSError as exc:
                self.skipTest(f"symlink creation unavailable: {exc}")

            rel_user = os.path.relpath(user_script, user_site).replace("\\", "/")
            _write_graphify_dist(
                user_site,
                [f"{rel_user},{_sha256_record_digest(user_bytes)},{len(user_bytes)}"],
            )
            symlinked = subprocess.run([setup_python, str(resolver), "--version", "0.9.125"], env=env, capture_output=True, text=True)
            self.assertNotEqual(0, symlinked.returncode)

    def test_resolve_managed_graphify_trust_format_and_verified_run(self) -> None:
        root = Path(__file__).resolve().parents[2]
        resolver = root / "scripts" / "resolve_managed_graphify.py"

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            home = temp / "home"
            user_base = temp / "userbase"
            bin_dir = temp / "bin"
            home.mkdir()
            user_base.mkdir()
            bin_dir.mkdir()

            env = os.environ.copy()
            env["HOME"] = str(home)
            env["XDG_CONFIG_HOME"] = str(home / ".config")
            env["PYTHONUSERBASE"] = str(user_base)
            env["PATH"] = f"{bin_dir}{os.pathsep}{env.get('PATH', '')}"

            path_marker = temp / "path_ran.txt"
            (bin_dir / "graphify").write_text(f"#!/usr/bin/env bash\ntouch '{path_marker.as_posix()}'\n", encoding="utf-8", newline="\n")
            (bin_dir / "graphify").chmod(0o755)
            (bin_dir / "graphify.cmd").write_text(f"@echo off\r\ntype nul > \"{path_marker}\"\r\n", encoding="utf-8", newline="\n")

            setup_python = _resolve_setup_python(env)
            unconfigured = subprocess.run(
                [setup_python, str(resolver), "--run", "--", "query", "PlaybackService"],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertEqual(1, unconfigured.returncode)
            self.assertIn("trusted executable not configured", unconfigured.stderr)
            self.assertFalse(path_marker.exists())

            disallowed = subprocess.run(
                [setup_python, str(resolver), "--run", "--", "hook", "install"],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertEqual(2, disallowed.returncode)
            self.assertFalse(path_marker.exists())

            verified_marker = temp / "verified_ran.txt"
            if os.name == "nt":
                trusted_bin = temp / "trusted_graphify.cmd"
                trusted_bin.write_text(
                    f"@echo off\r\necho %GRAPHIFY_BACKEND%:%* > \"{verified_marker}\"\r\n",
                    encoding="utf-8",
                    newline="\n",
                )
            else:
                trusted_bin = temp / "trusted_graphify"
                trusted_bin.write_text(
                    f"#!/usr/bin/env bash\nprintf '%s:%s\\n' \"${{GRAPHIFY_BACKEND:-}}\" \"$*\" > '{verified_marker.as_posix()}'\n",
                    encoding="utf-8",
                    newline="\n",
                )
                trusted_bin.chmod(0o755)

            user_site, scripts_dir = _query_user_python_paths(setup_python, env)
            user_site.mkdir(parents=True, exist_ok=True)
            scripts_dir.mkdir(parents=True, exist_ok=True)
            target_name = "graphify.exe" if os.name == "nt" else "graphify"
            installed_bin = scripts_dir / target_name
            installed_bytes = trusted_bin.read_bytes()
            installed_bin.write_bytes(installed_bytes)
            installed_bin.chmod(0o755)
            rel_path = os.path.relpath(installed_bin, user_site).replace("\\", "/")
            _write_graphify_dist(
                user_site,
                [f"{rel_path},{_sha256_record_digest(installed_bytes)},{len(installed_bytes)}"],
            )
            trust_out = subprocess.run(
                [setup_python, str(resolver), "--version", "0.9.125", "--format", "trust"],
                env=env,
                capture_output=True,
                text=True,
                check=True,
            )
            expected_digest = hashlib.sha256(installed_bytes).hexdigest()
            self.assertEqual(f"{expected_digest}  {installed_bin.resolve().as_posix()}", trust_out.stdout.strip())

            trust_file = home / ".config" / "levyra" / "graphify.trusted"
            trust_file.parent.mkdir(parents=True, exist_ok=True)
            trust_file.write_text(f"{hashlib.sha256(installed_bytes).hexdigest()}  {trusted_bin.as_posix()}\n", encoding="utf-8", newline="\n")

            verified_run = subprocess.run(
                [setup_python, str(resolver), "--run", "--", "query", "PlaybackService"],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertEqual(0, verified_run.returncode, verified_run.stderr)
            self.assertFalse(path_marker.exists())
            self.assertEqual("none:query PlaybackService", verified_marker.read_text(encoding="utf-8").strip())

            trusted_bin.write_bytes(b"tampered")
            tampered_run = subprocess.run(
                [setup_python, str(resolver), "--run", "--", "query", "PlaybackService"],
                env=env,
                capture_output=True,
                text=True,
            )
            self.assertEqual(1, tampered_run.returncode)
            self.assertIn("trusted executable check failed", tampered_run.stderr)

    @unittest.skipUnless(hasattr(os, "symlink"), "symlinks unavailable")
    def test_write_graphify_trust_rejects_symlink(self) -> None:
        bash = find_bash()
        if not bash:
            self.skipTest("Bash is required for setup-ai.sh trust writer test")
        root = Path(__file__).resolve().parents[2]
        sh_text = (root / "scripts" / "setup-ai.sh").read_text(encoding="utf-8")
        sh_fn_match = re.search(r"(?ms)^write_graphify_trust\(\) \{.*?^\}", sh_text)
        self.assertIsNotNone(sh_fn_match)
        sh_fn = sh_fn_match.group(0)

        with tempfile.TemporaryDirectory() as directory:
            temp = Path(directory)
            target = temp / "existing_target.txt"
            target.write_text("keep-me\n", encoding="utf-8", newline="\n")
            trust_entry = f"{'a' * 64}  {(temp / 'graphify').as_posix()}"

            sh_config = temp / "sh_cfg"
            sh_trust_dir = sh_config / "levyra"
            sh_trust_dir.mkdir(parents=True)
            sh_trust_file = sh_trust_dir / "graphify.trusted"
            try:
                os.symlink(target, sh_trust_file)
            except OSError as exc:
                self.skipTest(f"symlink creation unavailable: {exc}")

            sh_env = os.environ.copy()
            sh_env["HOME"] = str(temp / "home")
            sh_env["XDG_CONFIG_HOME"] = str(sh_config)
            sh_symlink = subprocess.run(
                [bash, "-c", f"{sh_fn}\nwrite_graphify_trust \"$1\"", "_", trust_entry],
                env=sh_env,
                capture_output=True,
                text=True,
            )
            self.assertNotEqual(0, sh_symlink.returncode)
            self.assertNotIn("[ok] Trusted", sh_symlink.stdout)
            self.assertIn("Refusing symlinked graphify trust path", sh_symlink.stderr)
            self.assertEqual("keep-me\n", target.read_text(encoding="utf-8"))

            sh_trust_file.unlink()
            sh_regular = subprocess.run(
                [bash, "-c", f"{sh_fn}\nwrite_graphify_trust \"$1\"", "_", trust_entry],
                env=sh_env,
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertIn("[ok] Trusted graphify executable", sh_regular.stdout)
            self.assertEqual(f"{trust_entry}\n", sh_trust_file.read_text(encoding="utf-8"))

            powershell = find_powershell()
            if powershell:
                ps_text = (root / "scripts" / "setup-ai.ps1").read_text(encoding="utf-8")
                ps_fn_match = re.search(r"(?ms)^function Write-GraphifyTrust \{.*?^\}", ps_text)
                self.assertIsNotNone(ps_fn_match)
                ps_harness = temp / "invoke_trust.ps1"
                ps_harness.write_text(
                    "$ErrorActionPreference = 'Stop'\n"
                    f"{ps_fn_match.group(0)}\n"
                    f"Write-GraphifyTrust -TrustEntry '{trust_entry}'\n",
                    encoding="utf-8",
                    newline="\n",
                )

                ps_config = temp / "ps_cfg"
                ps_trust_dir = ps_config / "levyra"
                ps_trust_dir.mkdir(parents=True)
                ps_trust_file = ps_trust_dir / "graphify.trusted"
                os.symlink(target, ps_trust_file)

                ps_env = os.environ.copy()
                ps_env["HOME"] = str(temp / "home")
                ps_env["XDG_CONFIG_HOME"] = str(ps_config)
                ps_symlink = subprocess.run(
                    [powershell, "-NoProfile", "-File", str(ps_harness)],
                    env=ps_env,
                    capture_output=True,
                    text=True,
                )
                self.assertNotEqual(0, ps_symlink.returncode)
                self.assertNotIn("[ok] Trusted", ps_symlink.stdout)
                self.assertIn("Refusing symlinked graphify trust path", ps_symlink.stderr)
                self.assertEqual("keep-me\n", target.read_text(encoding="utf-8"))

                ps_trust_file.unlink()
                ps_regular = subprocess.run(
                    [powershell, "-NoProfile", "-File", str(ps_harness)],
                    env=ps_env,
                    capture_output=True,
                    text=True,
                    check=True,
                )
                self.assertIn("[ok] Trusted graphify executable", ps_regular.stdout)
                self.assertEqual(f"{trust_entry}\n", ps_trust_file.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
