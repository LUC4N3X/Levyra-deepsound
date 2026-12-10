from __future__ import annotations

import json
import shutil
import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class IssueAssistantTest(unittest.TestCase):
    def _run_node(self, script: str) -> tuple[subprocess.CompletedProcess[str], dict[str, object]]:
        node = shutil.which("node")
        if not node:
            self.skipTest("node is not installed")

        result = subprocess.run(
            [node, "--input-type=module", "-e", script],
            cwd=ROOT,
            capture_output=True,
            text=True,
            check=False,
        )
        self.assertEqual(result.returncode, 0, result.stderr)
        lines = [line for line in result.stdout.splitlines() if line.strip()]
        self.assertTrue(lines, f"Expected JSON output from node, got stdout={result.stdout!r}")
        return result, json.loads(lines[-1])

    def test_workflow_enforces_least_privilege_and_safe_triggers(self) -> None:
        workflow = (ROOT / ".github" / "workflows" / "issue-assistant.yml").read_text(encoding="utf-8")
        self.assertIn("issues:", workflow)
        self.assertNotIn("pull_request_target", workflow)
        self.assertIn("permissions: {}", workflow)
        self.assertIn("contents: read", workflow)
        self.assertIn("issues: write", workflow)
        self.assertNotIn("models:", workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertNotIn("pull-requests: write", workflow)
        self.assertIn("persist-credentials: false", workflow)
        self.assertIn("github.repository_owner", workflow)
        self.assertIn("COLLABORATOR", workflow)
        self.assertRegex(workflow, r"actions/checkout@[0-9a-f]{40}")
        self.assertRegex(workflow, r"actions/setup-node@[0-9a-f]{40}")
        self.assertNotIn("github.event.issue.title", workflow)
        self.assertNotIn("github.event.issue.body", workflow)

    def test_issue_chooser_requires_a_template(self) -> None:
        config = (ROOT / ".github" / "ISSUE_TEMPLATE" / "config.yml").read_text(encoding="utf-8")
        self.assertIn("blank_issues_enabled: false", config)
        crash_report = (ROOT / "app" / "src" / "main" / "java" / "com" / "luc4n3x" / "levyra" / "diagnostics" / "CrashReport.kt").read_text(encoding="utf-8")
        self.assertIn("issues/new?template=&title=", crash_report)

    def test_node_filtering_and_reply_behavior(self) -> None:
        script = r"""
        import assert from 'node:assert/strict';
        import {
          FOOTER,
          MARKER,
          buildReply,
          formatComment,
          hasExistingAssistantComment,
          shouldSkipIssue,
        } from './scripts/issue_assistant.mjs';

        assert.equal(shouldSkipIssue({ state: 'open', user: { login: 'alice', type: 'User' }, author_association: 'NONE' }, 'LUC4N3X'), null);
        assert.ok(shouldSkipIssue({ state: 'open', user: { login: 'LUC4N3X', type: 'User' }, author_association: 'OWNER' }, 'LUC4N3X'));
        assert.ok(shouldSkipIssue({ state: 'open', user: { login: 'github-actions[bot]', type: 'Bot' }, author_association: 'NONE' }, 'LUC4N3X'));
        assert.ok(shouldSkipIssue({ state: 'open', user: { login: 'helper', type: 'User' }, author_association: 'COLLABORATOR' }, 'LUC4N3X'));
        assert.ok(shouldSkipIssue({ state: 'open', pull_request: {}, user: { login: 'alice', type: 'User' }, author_association: 'NONE' }, 'LUC4N3X'));

        assert.equal(hasExistingAssistantComment([{ body: 'hello', user: { login: 'alice', type: 'User' } }]), false);
        assert.equal(hasExistingAssistantComment([{ body: `${MARKER}\nSpoof`, user: { login: 'alice', type: 'User' } }]), false);
        assert.equal(hasExistingAssistantComment([{ body: `${MARKER}\nThanks`, user: { login: 'github-actions[bot]', type: 'Bot' } }]), true);

        const fallback = buildReply({ title: 'Crash', body: 'App crashes', labels: [{ name: 'bug' }] });
        assert.ok(fallback.includes('Thanks'));
        assert.ok(fallback.includes('Levyra version'));

        const longWithoutSteps = buildReply({
          title: 'Crash on start',
          body: 'Using Levyra 3.2.9 on Android 15 Pixel 8 and the playback screen suddenly crashes with OutOfMemoryError.',
          labels: [{ name: 'bug' }],
        });
        assert.ok(longWithoutSteps.includes('short steps to reproduce'));

        const withSteps = buildReply({
          title: 'Crash on start',
          body: 'Levyra 3.2.9 on Android 15\n1. Open queue\n2. Tap shuffle',
          labels: [{ name: 'bug' }],
        });
        assert.ok(!withSteps.includes('short steps to reproduce'));

        const versionInTitle = buildReply({
          title: 'Queue freezes on Android 15 - Levyra 3.2.9',
          body: '1. Open queue\n2. Tap shuffle',
          labels: [{ name: 'bug' }],
        });
        assert.ok(!versionInTitle.includes('Levyra version'));
        assert.ok(!versionInTitle.includes('device or OS'));

        const withVideo = buildReply({
          title: 'Automix transitions with audio artifacts at end',
          body: 'I found audio anomalies at end of transitions. I attach video.\nhttps://github.com/user-attachments/assets/e32a9270-4abb-4b87-8dd3-294633f7e67d',
          labels: [],
        });
        assert.equal(withVideo, 'Thanks for reporting this and for the attachment. Could you reply with your Levyra version and your device or OS so the maintainer can investigate faster?');

        const completeWithScreenshot = buildReply({
          title: 'Queue freezes on Android 15 - Levyra 3.2.9',
          body: 'Queue freezes after a while.\n![screen](https://example.com/shot.png)',
          labels: [],
        });
        assert.equal(completeWithScreenshot, 'Thanks for reporting this and for the attachment.');

        const crashReport = buildReply({
          title: '[Crash] ANR on Android 17 - Levyra 3.2.9',
          body: '## Logs or error details\n````text\nCrash time (UTC): 2026-12-08T16:57:01.132Z\nSource: Android process exit record\n````',
          labels: [],
        });
        assert.ok(crashReport.startsWith('Thanks for sending this crash report.'));
        assert.ok(!crashReport.includes('Could you reply'));
        assert.ok(!crashReport.includes('If you have crash logs'));

        const pastedMarkerWithoutVersion = buildReply({
          title: 'App crashed',
          body: 'Crash time (UTC): yesterday on my Pixel',
          labels: [],
        });
        assert.ok(pastedMarkerWithoutVersion.includes('Levyra version'));

        const comment = formatComment('Thanks for reporting this. Could you share your Levyra version?');
        assert.ok(comment.startsWith(MARKER));
        assert.ok(comment.endsWith(FOOTER));

        console.log(JSON.stringify({ ok: true }));
        """
        _, data = self._run_node(script)
        self.assertTrue(data["ok"])

    def test_node_dry_run_and_single_post(self) -> None:
        script = r"""
        import assert from 'node:assert/strict';
        import { mkdtemp, rm, writeFile } from 'node:fs/promises';
        import os from 'node:os';
        import path from 'node:path';
        import {
          FOOTER,
          MARKER,
          main,
        } from './scripts/issue_assistant.mjs';

        const originalFetch = globalThis.fetch;
        const originalEnv = { ...process.env };
        const tmpDir = await mkdtemp(path.join(os.tmpdir(), 'levyra-issue-assistant-'));
        try {
          const eventPath = path.join(tmpDir, 'event.json');
          await writeFile(eventPath, JSON.stringify({
            issue: {
              number: 42,
              state: 'open',
              title: 'Playback stops',
              body: 'App stops playing',
              labels: [{ name: 'bug' }],
              user: { login: 'alice', type: 'User' },
              author_association: 'NONE',
            },
          }), 'utf8');

          const posted = [];
          globalThis.fetch = async (url, init = {}) => {
            const target = String(url);
            if (target.endsWith('/comments') && init.method === 'POST') {
              posted.push(JSON.parse(init.body));
              return new Response(JSON.stringify({ id: 1 }), { status: 201 });
            }
            if (target.includes('/comments')) {
              return new Response('[]', { status: 200 });
            }
            throw new Error(`Unexpected fetch URL: ${target}`);
          };

          process.env.GITHUB_REPOSITORY = 'LUC4N3X/Levyra-deepsound';
          process.env.GITHUB_TOKEN = 'test-token';
          process.env.GITHUB_EVENT_NAME = 'issues';
          process.env.GITHUB_EVENT_PATH = eventPath;
          process.env.INPUT_DRY_RUN = 'true';
          await main();
          assert.equal(posted.length, 0);

          process.env.INPUT_DRY_RUN = 'false';
          await main();
          assert.equal(posted.length, 1);
          assert.ok(posted[0].body.startsWith(MARKER));
          assert.ok(posted[0].body.endsWith(FOOTER));
        } finally {
          globalThis.fetch = originalFetch;
          process.env = originalEnv;
          await rm(tmpDir, { recursive: true, force: true });
        }

        console.log(JSON.stringify({ ok: true }));
        """
        _, data = self._run_node(script)
        self.assertTrue(data["ok"])


if __name__ == "__main__":
    unittest.main()
