from __future__ import annotations

import fnmatch
import hashlib
import json
import os
import subprocess
import tempfile
import time
import unittest
from pathlib import Path

from scripts.ai_quality_gate import find_bash, find_powershell
from scripts.validate_claude_bootstrap import main as validate_claude_bootstrap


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
            fake_uv = bin_dir / "uv"
            fake_uv.write_text(f"#!/usr/bin/env bash\nif [ \"$1 $2\" = \"tool dir\" ]; then echo '{empty_uv_bin.as_posix()}'; fi\n", encoding="utf-8", newline="\n")
            fake_uv.chmod(0o755)
            fake_uv_cmd = bin_dir / "uv.cmd"
            fake_uv_cmd.write_text(f"@echo off\r\nif \"%1 %2\"==\"tool dir\" echo {empty_uv_bin}\r\n", encoding="utf-8", newline="\n")

            env = os.environ.copy()
            env["HOME"] = str(home)
            env["PYTHONUSERBASE"] = str(user_base)
            env["PATH"] = f"{bin_dir}{os.pathsep}{env.get('PATH', '')}"

            sh_result = subprocess.run(
                [bash, str(root / "scripts" / "setup-ai.sh"), "--dry-run", "--skip-hooks", "--skip-matt-skills"],
                cwd=root,
                env=env,
                capture_output=True,
                text=True,
                check=True,
            )
            self.assertIn("[dry-run] Install the graphify code map", sh_result.stdout)
            self.assertNotIn("already installed", sh_result.stdout)
            self.assertFalse(marker.exists())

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
                self.assertIn("[dry-run] Install the graphify code map", ps_result.stdout)
                self.assertNotIn("already installed", ps_result.stdout)
                self.assertFalse(marker.exists())


if __name__ == "__main__":
    unittest.main()
