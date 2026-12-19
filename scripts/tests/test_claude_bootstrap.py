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

from scripts.ai_quality_gate import find_bash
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


if __name__ == "__main__":
    unittest.main()
