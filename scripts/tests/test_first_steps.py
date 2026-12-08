from __future__ import annotations

import json
import re
import shutil
import subprocess
import tempfile
import unittest
from html.parser import HTMLParser
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class _SvgValidator(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.root_tag: str | None = None
        self.root_attrs: dict[str, str | None] = {}
        self.closed_svg = False
        self.has_title = False
        self.tag_stack: list[str] = []
        self.balanced = True

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if self.root_tag is None:
            self.root_tag = tag
            self.root_attrs = dict(attrs)
        if tag == "title":
            self.has_title = True
        self.tag_stack.append(tag)

    def handle_startendtag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if self.root_tag is None:
            self.root_tag = tag
            self.root_attrs = dict(attrs)
        if tag == "title":
            self.has_title = True

    def handle_endtag(self, tag: str) -> None:
        if not self.tag_stack or self.tag_stack[-1] != tag:
            self.balanced = False
        else:
            self.tag_stack.pop()
        if tag == "svg":
            self.closed_svg = True

    def is_valid_svg(self) -> bool:
        return (
            self.balanced
            and not self.tag_stack
            and self.root_tag == "svg"
            and self.closed_svg
            and self.has_title
        )


class FirstStepsAssetsAndWorkflowsTest(unittest.TestCase):
    def test_first_steps_svg_assets_are_valid_and_referenced(self) -> None:
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        names = (
            "levyra-first-steps-help-wanted",
            "levyra-first-steps-guide",
            "levyra-first-steps-discussions",
        )
        suffixes = ("", "-light", "-mobile", "-mobile-light")

        for name in names:
            for suffix in suffixes:
                rel = f"docs/assets/{name}{suffix}.svg"
                asset = ROOT / rel
                self.assertTrue(asset.is_file(), f"missing asset {rel}")
                raw = asset.read_text(encoding="utf-8")
                self.assertNotIn("<!DOCTYPE", raw.upper())
                self.assertNotIn("<!ENTITY", raw.upper())
                parser = _SvgValidator()
                parser.feed(raw)
                parser.close()
                self.assertTrue(parser.is_valid_svg(), f"invalid SVG structure in {rel}")
                self.assertEqual(parser.root_attrs.get("role"), "img")
                self.assertTrue(parser.root_attrs.get("viewbox"))
                self.assertIn(rel, readme)

    def test_welcome_workflow_enforces_security_boundaries(self) -> None:
        workflow = (ROOT / ".github" / "workflows" / "first-pr-welcome.yml").read_text(encoding="utf-8")
        self.assertIn("pull_request_target:", workflow)
        self.assertNotIn("actions/checkout", workflow)
        self.assertIn("permissions: {}", workflow)
        self.assertIn("issues: read", workflow)
        self.assertIn("pull-requests: write", workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertNotIn("issues: write", workflow)
        self.assertIn("<!-- levyra-first-pr-welcome -->", workflow)
        self.assertIn("github.repository_owner", workflow)
        self.assertIn("author_association != 'OWNER'", workflow)
        self.assertIn("COLLABORATOR", workflow)
        self.assertIn("hasPreviousPr || !reachedEnd", workflow)
        self.assertRegex(workflow, r"actions/github-script@[0-9a-f]{40}")

    def test_first_issue_welcome_workflow_enforces_security_boundaries(self) -> None:
        workflow = (ROOT / ".github" / "workflows" / "first-issue-welcome.yml").read_text(encoding="utf-8")
        self.assertIn("issues:", workflow)
        self.assertNotIn("actions/checkout", workflow)
        self.assertIn("permissions: {}", workflow)
        self.assertIn("issues: write", workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertNotIn("pull-requests: write", workflow)
        self.assertIn("<!-- levyra-first-issue-welcome -->", workflow)
        self.assertIn("github.repository_owner", workflow)
        self.assertIn("COLLABORATOR", workflow)
        self.assertIn("hasPreviousIssue || !reachedEnd", workflow)
        self.assertRegex(workflow, r"actions/github-script@[0-9a-f]{40}")

    def test_update_contributors_workflow_uses_pinned_actions_and_readme_only(self) -> None:
        workflow = (ROOT / ".github" / "workflows" / "update-contributors.yml").read_text(encoding="utf-8")
        self.assertRegex(workflow, r"actions/checkout@[0-9a-f]{40}")
        self.assertRegex(workflow, r"actions/setup-node@[0-9a-f]{40}")
        self.assertRegex(workflow, r"actions/github-script@[0-9a-f]{40}")
        self.assertIn("actions: read", workflow)
        self.assertIn("contents: write", workflow)
        self.assertIn("git add README.md docs/assets/contributors", workflow)
        self.assertIn("!endsWith(github.actor, '[bot]')", workflow)
        self.assertIn("update-readme-badges.yml", workflow)
        self.assertIn("git rebase origin/main", workflow)

    def test_svg_validator_rejects_unbalanced_tags(self) -> None:
        parser = _SvgValidator()
        parser.feed('<svg role="img" viewBox="0 0 1 1"><title>x</title><g></svg>')
        parser.close()
        self.assertFalse(parser.is_valid_svg())

    def test_readme_contains_circular_contributor_wall_including_bots_and_weblate(self) -> None:
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        match = re.search(
            r"<!-- LEVYRA-CONTRIBUTORS:START -->(.*?)<!-- LEVYRA-CONTRIBUTORS:END -->",
            readme,
            re.DOTALL,
        )
        self.assertIsNotNone(match)
        block = match.group(1)
        self.assertIn("https://github.com/LUC4N3X", block)
        self.assertIn("weblate", block.lower())
        self.assertIn("coderabbit", block.lower())
        self.assertIn("greptile", block.lower())
        self.assertIn("github-actions", block.lower())
        self.assertIn("dependabot", block.lower())
        for rel in re.findall(r'src="(docs/assets/contributors/[a-z0-9-]+\.svg)\?v=2"', block):
            asset = ROOT / rel
            self.assertTrue(asset.is_file(), f"missing contributor avatar {rel}")
            raw = asset.read_text(encoding="utf-8")
            self.assertNotIn("<!DOCTYPE", raw.upper())
            parser = _SvgValidator()
            parser.feed(raw)
            parser.close()
            self.assertTrue(parser.is_valid_svg(), f"invalid contributor SVG {rel}")
            self.assertIn('viewBox="0 0 48 48"', raw)

    def test_update_contributors_script_includes_bots_and_sorts_deterministically(self) -> None:
        node = shutil.which("node")
        if not node:
            self.skipTest("node is not installed")

        fixture = [
            {"login": "github-actions[bot]", "id": 1, "type": "Bot", "contributions": 9999},
            {"login": "coderabbitai[bot]", "id": 2, "type": "Bot", "contributions": 20},
            {"login": "weblate", "id": 3, "type": "User", "contributions": 25},
            {"login": "example[bot]", "id": 4, "type": "Bot", "contributions": 2},
            {"login": "example-bot", "id": 5, "type": "User", "contributions": 2},
            {"login": "bob", "id": 200, "type": "User", "contributions": 3},
            {"login": "alice", "id": 100, "type": "User", "contributions": 3},
            {"login": "LUC4N3X", "id": 241364318, "type": "User", "contributions": 4047},
            {"login": "invalid_user!", "id": 300, "type": "User", "contributions": 10},
        ]

        with tempfile.TemporaryDirectory() as tmp:
            tmp_dir = Path(tmp)
            fixture_path = tmp_dir / "contributors.json"
            readme_path = tmp_dir / "README.md"
            avatars_dir = tmp_dir / "avatars"
            fixture_path.write_text(json.dumps(fixture), encoding="utf-8")
            readme_path.write_text(
                "Header\n<!-- LEVYRA-CONTRIBUTORS:START -->\n<!-- LEVYRA-CONTRIBUTORS:END -->\nFooter\n",
                encoding="utf-8",
            )

            result = subprocess.run(
                [
                    node,
                    str(ROOT / "scripts" / "update-contributors.mjs"),
                    "--fixture",
                    str(fixture_path),
                    "--readme",
                    str(readme_path),
                    "--avatars-dir",
                    str(avatars_dir),
                ],
                cwd=ROOT,
                capture_output=True,
                text=True,
                check=False,
            )
            self.assertEqual(result.returncode, 0, result.stderr)

            updated = readme_path.read_text(encoding="utf-8")
            self.assertIn("github-actions--bot.svg", updated)
            self.assertIn("coderabbitai--bot.svg", updated)
            self.assertIn("weblate.svg", updated)
            self.assertIn("example--bot.svg", updated)
            self.assertIn("example-bot.svg", updated)
            self.assertNotIn("invalid_user", updated)
            self.assertLess(updated.index("LUC4N3X"), updated.index("alice"))
            self.assertLess(updated.index("alice"), updated.index("bob"))
            self.assertLess(updated.index("bob"), updated.index("github-actions--bot.svg"))
            self.assertTrue((avatars_dir / "alice.svg").is_file())
            self.assertTrue((avatars_dir / "example--bot.svg").is_file())
            self.assertTrue((avatars_dir / "example-bot.svg").is_file())


if __name__ == "__main__":
    unittest.main()
