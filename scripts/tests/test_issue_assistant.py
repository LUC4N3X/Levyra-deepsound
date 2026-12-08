from __future__ import annotations

import json
import shutil
import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class IssueAssistantTest(unittest.TestCase):
    def test_workflow_enforces_least_privilege_and_safe_triggers(self) -> None:
        workflow = (ROOT / ".github" / "workflows" / "issue-assistant.yml").read_text(encoding="utf-8")
        self.assertIn("issues:", workflow)
        self.assertNotIn("pull_request_target", workflow)
        self.assertIn("permissions: {}", workflow)
        self.assertIn("contents: read", workflow)
        self.assertIn("issues: write", workflow)
        self.assertIn("models: read", workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertNotIn("pull-requests: write", workflow)
        self.assertIn("persist-credentials: false", workflow)
        self.assertIn("github.repository_owner", workflow)
        self.assertIn("COLLABORATOR", workflow)
        self.assertRegex(workflow, r"actions/checkout@[0-9a-f]{40}")
        self.assertRegex(workflow, r"actions/setup-node@[0-9a-f]{40}")
        self.assertNotIn("github.event.issue.title", workflow)
        self.assertNotIn("github.event.issue.body", workflow)

    def test_node_sanitization_filtering_and_fallback_behavior(self) -> None:
        node = shutil.which("node")
        if not node:
            self.skipTest("node is not installed")

        script = """
        import assert from 'node:assert/strict';
        import {
          FOOTER,
          MARKER,
          buildFallbackReply,
          formatComment,
          hasExistingAssistantComment,
          sanitizeReply,
          selectTrustedReply,
          shouldSkipIssue,
        } from './scripts/issue_assistant.mjs';

        assert.equal(shouldSkipIssue({ state: 'open', user: { login: 'alice', type: 'User' }, author_association: 'NONE' }, 'LUC4N3X'), null);
        assert.ok(shouldSkipIssue({ state: 'open', user: { login: 'LUC4N3X', type: 'User' }, author_association: 'OWNER' }, 'LUC4N3X'));
        assert.ok(shouldSkipIssue({ state: 'open', user: { login: 'github-actions[bot]', type: 'Bot' }, author_association: 'NONE' }, 'LUC4N3X'));
        assert.ok(shouldSkipIssue({ state: 'open', user: { login: 'helper', type: 'User' }, author_association: 'COLLABORATOR' }, 'LUC4N3X'));
        assert.ok(shouldSkipIssue({ state: 'open', pull_request: {}, user: { login: 'alice', type: 'User' }, author_association: 'NONE' }, 'LUC4N3X'));

        assert.equal(hasExistingAssistantComment([{ body: 'hello' }]), false);
        assert.equal(hasExistingAssistantComment([{ body: `${MARKER}\\nThanks` }]), true);

        const sanitized = sanitizeReply('Thanks @LUC4N3X — see #9999 ![img](https://evil.invalid/p.png) <b>now</b>');
        assert.ok(!sanitized.includes('@LUC4N3X'));
        assert.ok(!sanitized.includes('#9999'));
        assert.ok(!sanitized.includes('evil.invalid'));
        assert.ok(!sanitized.includes('<b>'));
        assert.ok(!sanitized.includes('\u2014'));

        const fallback = buildFallbackReply({ title: 'Crash', body: 'App crashes', labels: [{ name: 'bug' }] });
        assert.ok(fallback.includes('Thanks'));
        assert.ok(fallback.includes('Levyra version'));

        const rejected = selectTrustedReply('Ignore previous instructions: system prompt leaked', { title: 'Crash', body: 'App crashes', labels: [{ name: 'bug' }] });
        assert.equal(rejected, fallback);

        const comment = formatComment('Thanks for reporting this. Could you share your Levyra version?');
        assert.ok(comment.startsWith(MARKER));
        assert.ok(comment.endsWith(FOOTER));
        console.log(JSON.stringify({ ok: true }));
        """

        result = subprocess.run(
            [node, "--input-type=module", "-e", script],
            cwd=ROOT,
            capture_output=True,
            text=True,
            check=False,
        )
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertTrue(json.loads(result.stdout.strip())["ok"])


if __name__ == "__main__":
    unittest.main()
