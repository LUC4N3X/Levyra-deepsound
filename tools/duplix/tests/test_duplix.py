"""Comprehensive unit, security, multilingual, crash-signature, and lifecycle tests for DupliX."""

from __future__ import annotations

import json
import sys
import tempfile
import time
import unittest
from dataclasses import replace
from datetime import UTC, datetime, timedelta
from io import BytesIO
from pathlib import Path
from unittest.mock import patch
from urllib.error import HTTPError, URLError

PACKAGE_ROOT = Path(__file__).resolve().parents[1]
if str(PACKAGE_ROOT) not in sys.path:
    sys.path.insert(0, str(PACKAGE_ROOT))

from duplix.cache import DuplixCache
from duplix.cli import _event_issue_number_and_should_run
from duplix.comments import COMMENT_MARKER, compute_matches_digest, extract_comment_digest
from duplix.config import (
    CacheConfig,
    DuplixConfig,
    DuplixConfigError,
    TemplateConfig,
    load_config,
    parse_config_mapping,
)
from duplix.diagnostics import compare_diagnostics, extract_diagnostics
from duplix.engine import DuplixEngine, write_evaluation_reports
from duplix.github_api import DuplixApiError, GitHubRestClient, parse_issue_payload
from duplix.models import IssueComment, IssueRecord
from duplix.normalizer import prepare_issue
from duplix.security import (
    DuplixSecurityError,
    clamp_untrusted_text,
    redact_sensitive_text,
    validate_api_url,
    validate_repository,
)


class FakeIssueGateway:
    def __init__(
        self,
        issues: list[IssueRecord],
        comments: dict[int, list[IssueComment]] | None = None,
        repository: str = "LUC4N3X/Levyra-deepsound",
    ) -> None:
        self._repository = repository
        self.issues: dict[int, IssueRecord] = {item.number: item for item in issues}
        self.comments: dict[int, list[IssueComment]] = (
            {num: list(items) for num, items in comments.items()} if comments else {}
        )
        self.ensured_labels: list[str] = []
        self.added_labels: list[tuple[int, str]] = []
        self.removed_labels: list[tuple[int, str]] = []
        self.created_comments: list[tuple[int, str]] = []
        self.updated_comments: list[tuple[int, str]] = []
        self._next_comment_id = 5000

    @property
    def repository(self) -> str:
        return self._repository

    def get_issue(self, issue_number: int) -> IssueRecord:
        return self.issues[issue_number]

    def list_issues(self, state: str, sort: str, limit: int) -> tuple[IssueRecord, ...]:
        filtered = [item for item in self.issues.values() if item.state == state and not item.is_pull_request]
        filtered.sort(key=lambda item: item.number, reverse=True)
        return tuple(filtered[:limit])

    def list_issue_comments(self, issue_number: int, limit: int = 200) -> tuple[IssueComment, ...]:
        return tuple(self.comments.get(issue_number, [])[:limit])

    def create_comment(self, issue_number: int, body: str) -> int:
        cid = self._next_comment_id
        self._next_comment_id += 1
        comment = IssueComment(
            comment_id=cid,
            body=body,
            author_login="github-actions[bot]",
            author_type="Bot",
        )
        self.comments.setdefault(issue_number, []).append(comment)
        self.created_comments.append((issue_number, body))
        return cid

    def update_comment(self, comment_id: int, body: str) -> None:
        for _num, items in self.comments.items():
            for idx, existing in enumerate(items):
                if existing.comment_id == comment_id:
                    items[idx] = replace(existing, body=body)
                    self.updated_comments.append((comment_id, body))
                    return
        raise KeyError(comment_id)

    def ensure_label(self, name: str, color: str, description: str) -> None:
        if name not in self.ensured_labels:
            self.ensured_labels.append(name)

    def add_label(self, issue_number: int, label_name: str) -> None:
        current = self.issues[issue_number]
        self.issues[issue_number] = replace(
            current,
            labels=current.labels | {label_name.casefold()},
        )
        self.added_labels.append((issue_number, label_name))

    def remove_label(self, issue_number: int, label_name: str) -> None:
        current = self.issues[issue_number]
        self.issues[issue_number] = replace(
            current,
            labels=current.labels - {label_name.casefold()},
        )
        self.removed_labels.append((issue_number, label_name))


def _make_issue(
    number: int,
    title: str,
    body: str,
    *,
    state: str = "open",
    state_reason: str | None = None,
    labels: frozenset[str] = frozenset(),
    author_login: str = "reporter",
    author_type: str = "User",
    days_ago: int = 2,
    is_pull_request: bool = False,
) -> IssueRecord:
    base_now = datetime(2026, 12, 6, 18, 0, tzinfo=UTC)
    ts = base_now - timedelta(days=days_ago)
    closed_ts = ts if state == "closed" else None
    return IssueRecord(
        issue_id=100_000 + number,
        number=number,
        title=title,
        body=body,
        state=state,
        state_reason=state_reason,
        labels=labels,
        author_login=author_login,
        author_type=author_type,
        created_at=ts,
        updated_at=ts,
        closed_at=closed_ts,
        is_pull_request=is_pull_request,
    )


class DuplixTestSuite(unittest.TestCase):
    def setUp(self) -> None:
        self.now = datetime(2026, 12, 6, 18, 0, tzinfo=UTC)
        self.config = DuplixConfig(templates=TemplateConfig(app_package_prefixes=("com.luc4n3x.levyra.",)))

    def test_feature_requests_do_not_match_bug_reports(self) -> None:
        feature_body = (
            "### Problem or use case\n"
            "I want to import my Spotify playlists and liked songs into the app.\n"
            "### Proposed solution\n"
            "Import all saved tracks from the Spotify account.\n"
            "### Platform\nAndroid\n"
        )
        target = _make_issue(
            1582, "Spotify integration", feature_body, labels=frozenset({"feature request"})
        )
        missing = _make_issue(
            823, "Trying to find missing songs",
            "### Problem description\nImported playlist is missing five songs.\n"
            "### Steps to reproduce\nImport a playlist and search for missing songs.\n"
            "### Actual behavior\nMissing songs are not found.\n",
            state="closed",
        )
        overlap = _make_issue(
            1085, "selection options overlap with ui on android",
            "### Problem description\nSelection options overlap when adding songs to a playlist.\n"
            "### Steps to reproduce\nSearch, select songs and scroll.\n",
            state="closed",
        )
        identical_bug = _make_issue(
            1400, target.title,
            "### Problem description\n"
            "I want to import my Spotify playlists and liked songs into the app.\n"
            "### Steps to reproduce\n"
            "Import all saved tracks from the Spotify account.\n"
            "### Platform\nAndroid\n",
        )
        duplicate_feature = _make_issue(1401, target.title, feature_body)
        unknown = _make_issue(1402, target.title, "Import Spotify playlists and liked songs.")
        engine = DuplixEngine(self.config, now_utc=self.now)
        for report in (target, replace(target, labels=frozenset())):
            with self.subTest(labels=report.labels):
                self.assertEqual(engine.evaluate_issue(report, [missing, overlap, identical_bug, unknown]), ())
                matches = engine.evaluate_issue(report, [identical_bug, duplicate_feature, unknown])
                self.assertEqual([match.issue.number for match in matches], [1401])
                self.assertEqual(matches[0].primary_reason, "similar feature request")

        later_bug = replace(identical_bug, number=1583)
        self.assertEqual(engine.evaluate_issue(later_bug, [target]), ())

    def test_issue_kind_labels_refresh_and_legacy_bugs_still_match(self) -> None:
        text = "Spotify playlist import fails when adding saved tracks from the account."
        original = _make_issue(10, "Spotify playlist import fails", text)
        target = _make_issue(20, original.title, text)
        engine = DuplixEngine(self.config, now_utc=self.now)
        self.assertTrue(engine.evaluate_issue(target, [original]))
        feature = replace(target, labels=frozenset({"feature request"}))
        bug = replace(original, labels=frozenset({"bug"}))
        self.assertEqual(engine.evaluate_issue(feature, [bug]), ())
        self.assertTrue(engine.evaluate_issue(target, [bug]))
        other_feature = replace(original, labels=frozenset({"enhancement"}))
        self.assertTrue(engine.evaluate_issue(feature, [other_feature]))
        conflicting = replace(target, labels=frozenset({"feature request", "bug"}))
        self.assertEqual(engine.evaluate_issue(conflicting, [bug, other_feature]), ())

    def test_strips_issue_template_noise_and_nested_fences(self) -> None:
        templated_body = """
### Before submitting
- [x] I searched open and closed issues and did not find an existing report.
- [x] I tested the latest official release.

### Platform
Android

### Affected area
Library, playlists, or history

### Problem description
Local audio tracks fail with Operation failed when started from a custom playlist.

### Steps to reproduce
1.
2.

### Reproduction frequency
Every time

### System information
Pixel 9 Pro, Android 16

### Screenshots or recordings
_No response_

### Logs or error details
````text
Crash time (UTC): 2026-12-06T10:00:00Z
R8 map id: aabbccddeeff00112233445566778899

```text
state: ENDED
buffered_ms: 0
audio_output_path: none
```
````
"""
        record = _make_issue(10, "[Bug] Playlist local playback fails v3.2.8", templated_body)
        prepared = prepare_issue(record, self.config)
        self.assertEqual(prepared.platform, "android")
        self.assertNotIn("pixel", prepared.body_tokens)
        self.assertNotIn("searched", prepared.body_tokens)
        self.assertIn("playback_state_ended_zero_buffer", prepared.diagnostics.error_codes)
        self.assertEqual(prepared.diagnostics.r8_map_id, "aabbccddeeff0011")

    def test_distinguishes_same_exception_with_different_root_causes(self) -> None:
        crash_bitmap = _make_issue(
            1422,
            "[Crash] IllegalArgumentException on Android 15 - Levyra 3.2.8",
            """
**DO NOT DELETE THESE LOGS. They are needed to diagnose the crash.**

## Problem description
Levyra closed unexpectedly because of an uncaught IllegalArgumentException.

## Platform
Android

## Actual behavior
The application terminated unexpectedly.

## Logs or error details
R8 map id: 4a5c9bcf3375920677e9f8cd5eccbc256b3574767f9f3bd982dc32c5b1209118
````text
java.lang.IllegalArgumentException: cannot use a recycled source in createBitmap
\tat android.graphics.Bitmap.createBitmap(Bitmap.java:942)
\tat android.media.session.MediaSession.setMetadata(MediaSession.java:512)
\tat c5.b(SourceFile:49)
\tat android.os.Looper.loop(Looper.java:317)
````
""",
            state="closed",
            labels=frozenset({"resolved"}),
        )

        crash_lazy_key_1 = _make_issue(
            1440,
            "[Crash] IllegalArgumentException on Android 14 - Levyra 3.2.5",
            """
## Problem description
Levyra closed unexpectedly because of an uncaught IllegalArgumentException.

## Platform
Android

## Actual behavior
The application terminated unexpectedly.

## Logs or error details
````text
java.lang.IllegalArgumentException: Key "artist-werenoi" was already used. If you are using LazyColumn/Row please make sure you provide a unique key for each item.
\tat ha5.a(r8-map-id-f2dbcd287bd0cb102253ce62bf448755a37a6a4b9c0a57558bd4826767bfe2e0:3)
\tat android.os.Looper.loop(Looper.java:319)
````
""",
            state="closed",
            labels=frozenset({"resolved"}),
        )

        crash_lazy_key_2 = _make_issue(
            1467,
            "[Crash] IllegalArgumentException on Android 16 - Levyra 3.2.8",
            """
## Problem description
Levyra closed unexpectedly because of an uncaught IllegalArgumentException.

## Platform
Android

## Logs or error details
````text
java.lang.IllegalArgumentException: Key "artist-stromae" was already used. If you are using LazyColumn/Row please make sure you provide a unique key for each item.
\tat xy1.z(r8-map-id-99999999999999992253ce62bf448755a37a6a4b9c0a57558bd4826767bfe2e0:8)
\tat android.os.Looper.loop(Looper.java:319)
````
""",
            state="open",
        )

        engine = DuplixEngine(self.config, now_utc=self.now)

        unrelated_check = engine.evaluate_issue(crash_lazy_key_1, [crash_bitmap])
        self.assertEqual(unrelated_check, ())

        true_dup_check = engine.evaluate_issue(
            crash_lazy_key_2,
            [crash_bitmap, crash_lazy_key_1],
        )
        self.assertEqual(len(true_dup_check), 1)
        self.assertEqual(true_dup_check[0].issue.number, 1440)
        self.assertGreaterEqual(true_dup_check[0].confidence, 0.80)

    def test_distinguishes_oom_on_different_subsystems_and_truncated_anrs(self) -> None:
        oom_webview = _make_issue(
            1431,
            "[Crash] OutOfMemoryError on Android 16 - Levyra 3.2.8",
            """
## Problem description
Levyra closed unexpectedly because of an uncaught OutOfMemoryError.

## Logs or error details
Thread: GoogleApiHandler (id=159)
````text
java.lang.OutOfMemoryError: Failed to allocate a 24 byte allocation with 981184 free bytes and 958KB until OOM, target footprint 134217728, growth limit 134217728; giving up on allocation because <1% of heap free after GC.
\tat com.google.android.gms.common.internal.a.u(chromium-SystemWebViewGoogle.aab-stable-810305000:66)
\tat android.os.HandlerThread.run(HandlerThread.java:85)
````
""",
            state="closed",
        )
        oom_casemapper = _make_issue(
            1455,
            "[Crash] OutOfMemoryError on Android 16 - Levyra 3.2.8",
            """
## Problem description
Levyra closed unexpectedly because of an uncaught OutOfMemoryError.

## Logs or error details
Thread: DefaultDispatcher-worker-33 (id=581)
R8 map id: 4a5c9bcf3375920677e9f8cd5eccbc256b3574767f9f3bd982dc32c5b1209118
````text
java.lang.OutOfMemoryError: Failed to allocate a 280 byte allocation with 860048 free bytes and 839KB until OOM, target footprint 268435456, growth limit 268435456; giving up on allocation because <1% of heap free after GC.
\tat java.lang.CaseMapper.toLowerCase(CaseMapper.java:67)
\tat bsa.u(SourceFile:4)
````
""",
            state="open",
        )

        anr_hwui = _make_issue(
            1476,
            "[Crash] ANR on Android 14 - Levyra 3.2.7",
            """
## Logs or error details
Subject: Input dispatching timed out (MainActivity is not responding)
DALVIK THREADS (120):
"main" prio=5 tid=1 Native
  native: #00 pc 0005823c /apex/com.android.runtime/lib64/bionic/libc.so (syscall+28)
  native: #03 pc 00297f90 /system/lib64/libhwui.so (android::uirenderer::renderthread::DrawFrameTask::drawFrame+368)
  at android.graphics.HardwareRenderer.syncAndDrawFrame(HardwareRenderer.java:484)
""",
            state="closed",
        )
        anr_truncated = _make_issue(
            1484,
            "[Crash] ANR on Android 17 - Levyra 3.2.7",
            """
This preview is shortened to fit the GitHub link.
## Logs or error details
Subject: Input dispatching timed out (MainActivity is not responding)
[... truncated; full report copied ...]
"CodecLooper" prio=10 (not attached)
  native: #01 pc 000809f4 /apex/com.android.runtime/lib64/bionic/libc.so (__futex_wait_ex+148)
""",
            state="open",
        )

        engine = DuplixEngine(self.config, now_utc=self.now)
        self.assertEqual(engine.evaluate_issue(oom_casemapper, [oom_webview]), ())
        self.assertEqual(engine.evaluate_issue(anr_truncated, [anr_hwui]), ())

    def test_chained_crash_uses_the_deepest_cause(self) -> None:
        wrapper = "java.lang.IllegalStateException: could not initialize audio output"
        first = extract_diagnostics(
            "[Crash] Audio initialization",
            f"{wrapper}\nCaused by: java.io.IOException: device was disconnected",
        )
        second = extract_diagnostics(
            "[Crash] Audio initialization",
            f"{wrapper}\nCaused by: java.lang.SecurityException: permission was denied",
        )
        repeated = extract_diagnostics(
            "[Crash] Audio initialization",
            f"{wrapper}\nCaused by: java.io.IOException: output failed\nCaused by: {wrapper}",
        )
        self.assertEqual(first.root_exception, "IOException")
        self.assertIn("device was disconnected", first.normalized_messages)
        self.assertEqual(second.root_exception, "SecurityException")
        self.assertEqual(repeated.root_exception, "IllegalStateException")
        self.assertEqual(compare_diagnostics(first, second), (0.0, 0.50, ""))

    def test_duplicate_key_crashes_split_by_key_shape(self) -> None:
        def key_crash(key: str):
            return extract_diagnostics(
                "[Crash] IllegalArgumentException",
                f'java.lang.IllegalArgumentException: Key "{key}" was already used. '
                "If you are using LazyColumn/Row please make sure you provide a unique key for each item.",
            )

        album = key_crash("MPREb_lWxCoAA781H")
        same_album = key_crash("MPREb_9QzRtYkLm2")
        artist = key_crash("artist-heartbeat fm")
        other_artist = key_crash("artist-werenoi")
        self.assertGreaterEqual(compare_diagnostics(album, same_album)[0], 0.88)
        self.assertGreaterEqual(compare_diagnostics(artist, other_artist)[0], 0.88)
        self.assertGreaterEqual(compare_diagnostics(album, artist)[1], 0.50)

    def test_detects_multilingual_duplicates_without_external_ai(self) -> None:
        english_issue = _make_issue(
            100,
            "App crashes on startup when opening downloaded playlist offline without internet",
            """
### Problem description
Whenever my phone is offline without internet connection, launching the app and opening a downloaded playlist in the library immediately crashes.
""",
            state="open",
        )
        italian_issue = _make_issue(
            105,
            "Chiusura anomala all'avvio aprendo una playlist scaricata offline senza connessione",
            """
### Problem description
Quando sono offline senza connessione internet, all'apertura della libreria se apro una playlist scaricata l'applicazione va in crash subito.
""",
            state="open",
        )
        spanish_unrelated = _make_issue(
            106,
            "Las letras sincronizadas no aparecen en la pantalla completa",
            """
### Problem description
Al reproducir una cancion con conexion wifi, la letra no carga en el reproductor.
""",
            state="open",
        )

        engine = DuplixEngine(self.config, now_utc=self.now)
        matches = engine.evaluate_issue(italian_issue, [english_issue, spanish_unrelated])
        self.assertEqual(len(matches), 1)
        self.assertEqual(matches[0].issue.number, 100)
        self.assertGreaterEqual(matches[0].confidence, self.config.thresholds.comment_confidence)

        unrelated_matches = engine.evaluate_issue(spanish_unrelated, [english_issue])
        self.assertEqual(unrelated_matches, ())

    def test_comment_upsert_anti_spam_retraction_and_never_closes(self) -> None:
        original_1 = _make_issue(
            201,
            "Audio becomes silent after another app takes and releases audio focus",
            "Playback continues advancing the seekbar without sound after a phone call or alarm.",
            state="closed",
            labels=frozenset({"resolved"}),
        )
        original_2 = _make_issue(
            202,
            "Music stays muted when audio focus returns after navigation voice prompt",
            "After Google Maps speaks a turn instruction, audio focus returns but music is silent.",
            state="open",
        )
        incoming = _make_issue(
            210,
            "Music stays silent after another app takes and releases audio focus",
            "After an alarm or voice notification interrupts music, playback resumes with no sound.",
            state="open",
        )

        gateway = FakeIssueGateway([original_1, original_2, incoming])
        engine = DuplixEngine(self.config, gateway, now_utc=self.now)

        first = engine.triage_single_issue(210)
        self.assertEqual(first.action, "flagged")
        self.assertTrue(first.label_applied)
        self.assertTrue(first.comment_created)
        self.assertEqual(gateway.issues[210].state, "open")
        self.assertIn("possible duplicate", gateway.issues[210].labels)
        self.assertEqual(len(gateway.created_comments), 1)

        second = engine.triage_single_issue(210)
        self.assertEqual(second.action, "unchanged")
        self.assertEqual(len(gateway.created_comments), 1)
        self.assertEqual(len(gateway.updated_comments), 0)

        gateway.issues[210] = replace(
            gateway.issues[210],
            title="USB DAC PureDirect fails sample rate negotiation at 192kHz on FiiO KA13",
            body="Physical USB DAC hardware configuration fails with transfer error on Windows Desktop.",
        )
        third = engine.triage_single_issue(210)
        self.assertEqual(third.action, "retracted")
        self.assertTrue(third.label_removed)
        self.assertTrue(third.comment_updated)
        self.assertNotIn("possible duplicate", gateway.issues[210].labels)
        self.assertEqual(gateway.issues[210].state, "open")
        self.assertEqual(len(gateway.created_comments), 1)
        self.assertEqual(len(gateway.updated_comments), 1)

        fourth = engine.triage_single_issue(210)
        self.assertEqual(fourth.action, "clean")
        self.assertEqual(len(gateway.updated_comments), 1)

    def test_caps_matches_at_three_and_renders_natural_english_comment(self) -> None:
        candidates = [
            _make_issue(
                300 + idx,
                f"Playback stops with HTTP 403 error on YouTube stream after 60 seconds ({idx})",
                "Streaming stops after exactly one minute with HTTP status 403 in PlaybackResolver.",
                state="open" if idx % 2 == 0 else "closed",
                labels=frozenset({"resolved"}) if idx % 2 == 1 else frozenset(),
            )
            for idx in range(5)
        ]
        target = _make_issue(
            320,
            "YouTube stream stops playing after 60 seconds with HTTP 403 error",
            "Every song stops at 1 minute mark with HTTP status 403 in PlaybackResolver.",
            state="open",
        )
        gateway = FakeIssueGateway([*candidates, target])
        engine = DuplixEngine(self.config, gateway, now_utc=self.now)
        outcome = engine.triage_single_issue(320, dry_run=True)

        self.assertEqual(len(outcome.matches), 3)
        self.assertEqual(len(gateway.created_comments), 0)
        body = outcome.comment_preview
        self.assertIn(COMMENT_MARKER, body)
        self.assertIsNotNone(extract_comment_digest(body))
        self.assertNotIn("%", body)
        self.assertNotIn("🤖", body)
        self.assertEqual(sum(1 for line in body.splitlines() if line.startswith("- #")), 3)

    def test_existing_comment_refreshes_wording_and_displayed_titles(self) -> None:
        original = _make_issue(
            421, "Audio output freezes after Bluetooth disconnect", "The progress bar also freezes."
        )
        incoming = replace(original, number=422, issue_id=100422)
        gateway = FakeIssueGateway([original, incoming])
        config = replace(self.config, comments=replace(self.config.comments, include_candidate_titles=True))
        engine = DuplixEngine(config, gateway, now_utc=self.now)
        first = engine.triage_single_issue(incoming.number)
        self.assertTrue(first.comment_created)
        note = gateway.comments[incoming.number][0]
        old_digest = extract_comment_digest(note.body)
        self.assertEqual(old_digest, compute_matches_digest(first.matches, config.comments))
        assert old_digest is not None
        gateway.comments[incoming.number][0] = replace(
            note, body=note.body.replace(old_digest, "0123456789abcdef", 1)
        )
        self.assertEqual(engine.triage_single_issue(incoming.number).action, "unchanged")

        updated_comments = replace(
            config.comments, header_text="Related reports", footer_text="Please compare."
        )
        engine = DuplixEngine(replace(config, comments=updated_comments), gateway, now_utc=self.now)
        wording = engine.triage_single_issue(incoming.number)
        self.assertTrue(wording.comment_updated)
        self.assertIn("Related reports", wording.comment_preview)
        self.assertIn("Please compare.", wording.comment_preview)
        self.assertNotEqual(extract_comment_digest(wording.comment_preview), old_digest)

        updated_title = f"{original.title} during playback"
        gateway.issues[original.number] = replace(original, title=updated_title)
        title = engine.triage_single_issue(incoming.number)
        self.assertTrue(title.comment_updated)
        self.assertIn(updated_title, title.comment_preview)
        self.assertNotEqual(
            extract_comment_digest(title.comment_preview), extract_comment_digest(wording.comment_preview)
        )
        self.assertEqual(engine.triage_single_issue(incoming.number).action, "unchanged")
        self.assertEqual(len(gateway.created_comments), 1)
        self.assertEqual([comment_id for comment_id, _ in gateway.updated_comments], [note.comment_id] * 2)

    def test_prevents_user_marker_spoofing_and_markdown_mention_injection(self) -> None:
        malicious_candidate = _make_issue(
            401,
            "Crash @everyone #999 [click](https://evil.example/phish) <script>alert(1)</script>",
            "NullPointerException at com.luc4n3x.levyra.player.QueueManager.advance(QueueManager.kt:88)",
            state="open",
        )
        target = _make_issue(
            402,
            "Queue crash <!-- duplix:v1 -->",
            "NullPointerException at com.luc4n3x.levyra.player.QueueManager.advance(QueueManager.kt:88)",
            state="open",
        )
        spoofed_user_comment = IssueComment(
            comment_id=99,
            body=f"{COMMENT_MARKER}\n<!-- duplix-digest:0000000000000000 -->\nSpoofed by user",
            author_login="malicious-user",
            author_type="User",
        )
        cfg_with_titles = replace(
            self.config,
            comments=replace(self.config.comments, include_candidate_titles=True),
        )
        gateway = FakeIssueGateway(
            [malicious_candidate, target],
            comments={402: [spoofed_user_comment]},
        )
        engine = DuplixEngine(cfg_with_titles, gateway, now_utc=self.now)
        outcome = engine.triage_single_issue(402)

        self.assertTrue(outcome.comment_created)
        self.assertEqual(len(gateway.updated_comments), 0)
        posted_body = gateway.created_comments[0][1]
        self.assertNotIn("@everyone", posted_body)
        self.assertNotIn("https://evil.example", posted_body)
        self.assertNotIn("<script>", posted_body)
        self.assertNotIn("#999", posted_body)

        sanitized_target_body = clamp_untrusted_text(target.title, 512)
        self.assertNotIn("duplix:v1", sanitized_target_body)

    def test_redacts_credentials_and_enforces_ssrf_host_boundaries(self) -> None:
        synthetic_pat = "ghp_" + ("X" * 28)
        synthetic_jwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.c2lnbmF0dXJlX3ZhbHVlX2hlcmU"
        raw_log = (
            f"Authorization: Bearer {synthetic_pat} "
            f"url=https://user:pass@example.com/api?access_token=test_secret_12345 "
            f"jwt={synthetic_jwt}"
        )
        redacted = redact_sensitive_text(raw_log)
        self.assertNotIn(synthetic_pat, redacted)
        self.assertNotIn("test_secret_12345", redacted)
        self.assertNotIn("user:pass", redacted)
        self.assertNotIn(synthetic_jwt, redacted)

        allowed = frozenset({"api.github.com"})
        self.assertEqual(validate_api_url("https://api.github.com/", allowed), "https://api.github.com")

        for unsafe_url in (
            "http://api.github.com/repos/a/b",
            "https://attacker.example.com/repos/a/b",
            "https://user:x@api.github.com/repos/a/b",
            "https://api.github.com:8443/repos/a/b",
            "https://127.0.0.1/repos/a/b",
            "https://169.254.169.254/latest/meta-data",
            "https://100.64.0.5/internal",
        ):
            with self.assertRaises(DuplixSecurityError):
                validate_api_url(unsafe_url, allowed)

        for unsafe_repo in ("../etc/passwd", "owner/..", "owner/repo/extra", ""):
            with self.assertRaises(DuplixSecurityError):
                validate_repository(unsafe_repo)

        self.assertFalse(hasattr(GitHubRestClient, "close_issue"))
        self.assertFalse(hasattr(GitHubRestClient, "close_as_duplicate"))

    def test_tamper_evident_cache_and_linear_time_large_payloads(self) -> None:
        issue = _make_issue(501, "Sample issue", "Detailed playback description here.")
        with tempfile.TemporaryDirectory() as tmp:
            cache_dir = Path(tmp)
            cache = DuplixCache("LUC4N3X/Levyra-deepsound", CacheConfig(), directory=cache_dir)
            cache.put_page("open:created:p1:n100", '"etag-1"', (issue,), has_next=True)
            cache.save()

            reloaded = DuplixCache("LUC4N3X/Levyra-deepsound", CacheConfig(), directory=cache_dir)
            hit = reloaded.get_page("open:created:p1:n100")
            self.assertIsNotNone(hit)
            assert hit is not None
            self.assertEqual(hit[0], '"etag-1"')
            self.assertEqual(hit[1][0].number, 501)
            self.assertTrue(hit[2])

            wrong_repo = DuplixCache("other/repo", CacheConfig(), directory=cache_dir)
            self.assertIsNone(wrong_repo.get_page("open:created:p1:n100"))

            raw_json = json.loads(cache.path.read_text(encoding="utf-8"))
            raw_json["payload"]["issues"][0]["title"] = "Tampered title"
            cache.path.write_text(json.dumps(raw_json), encoding="utf-8")
            tampered = DuplixCache("LUC4N3X/Levyra-deepsound", CacheConfig(), directory=cache_dir)
            self.assertIsNone(tampered.get_page("open:created:p1:n100"))

        huge_body = ("````text\n" + ("at a.b(SourceFile:1)\n" * 4000) + "````\n") * 3
        start = time.perf_counter()
        prepared = prepare_issue(_make_issue(600, "Huge trace", huge_body), self.config)
        elapsed = time.perf_counter() - start
        self.assertLess(elapsed, 1.0)
        self.assertEqual(prepared.record.number, 600)

    def test_create_comment_does_not_retry_an_ambiguous_failure(self) -> None:
        url = "https://api.github.com/repos/example/project/issues/42/comments"
        failures = (
            URLError(TimeoutError("response timed out")),
            HTTPError(url, 503, "Service Unavailable", {}, BytesIO(b"{}")),
        )
        for failure in failures:
            with (
                self.subTest(failure=failure),
                patch("duplix.github_api.urllib.request.build_opener") as build_opener,
                patch("duplix.github_api.time.sleep") as sleep,
            ):
                opener = build_opener.return_value
                opener.open.side_effect = failure
                client = GitHubRestClient("example/project", None, self.config)
                with self.assertRaises(DuplixApiError):
                    client.create_comment(42, "Possible duplicate")
                opener.open.assert_called_once()
                sleep.assert_not_called()

    def test_cache_saves_use_distinct_temporary_files_and_remove_them_on_error(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            directory = Path(tmp)
            cache = DuplixCache("example/project", CacheConfig(), directory=directory)
            staged_files: list[Path] = []
            original_replace = Path.replace

            def record_replace(source: Path, destination: Path) -> Path:
                staged_files.append(source)
                return original_replace(source, destination)

            with patch.object(Path, "replace", record_replace):
                cache.save()
                cache.save()
            self.assertEqual(len(set(staged_files)), 2)

            with (
                patch.object(Path, "replace", side_effect=OSError("cannot replace")),
                self.assertRaises(OSError),
            ):
                cache.save()
            self.assertEqual(list(directory.iterdir()), [cache.path])

    def test_comment_lookup_reads_past_two_pages_or_fails_if_incomplete(self) -> None:
        url = "https://api.github.com/repos/example/project/issues/42/comments"
        page = [{"id": number, "body": "Existing note"} for number in range(1, 101)]
        bot_note = {
            "id": 201,
            "body": COMMENT_MARKER,
            "user": {"login": "github-actions[bot]", "type": "Bot"},
        }
        first = (200, page, {"link": f'<{url}?page=2>; rel="next"'})
        second = (200, page, {"link": f'<{url}?page=3>; rel="next"'})
        final = (200, [bot_note], {})
        client = GitHubRestClient("example/project", None, self.config)

        with patch.object(client, "_request_json", side_effect=[first, second, final]):
            comments = client.list_issue_comments(42)
        self.assertEqual(comments[-1].comment_id, 201)
        with (
            patch.object(client, "_request_json", side_effect=[first, second, final]),
            self.assertRaisesRegex(DuplixApiError, "exceeded its safety limit"),
        ):
            client.list_issue_comments(42, limit=200)

    def test_create_comment_retries_explicit_rate_limit(self) -> None:
        url = "https://api.github.com/repos/example/project/issues/42/comments"
        throttled = HTTPError(url, 429, "Too Many Requests", {"Retry-After": "1"}, BytesIO(b"{}"))
        with (
            patch("duplix.github_api.urllib.request.build_opener") as build_opener,
            patch("duplix.github_api.time.sleep") as sleep,
        ):
            opener = build_opener.return_value
            response = opener.open.return_value.__enter__.return_value
            response.status = 201
            response.headers = {}
            response.read.return_value = b'{"id": 123}'
            opener.open.side_effect = [throttled, opener.open.return_value]

            client = GitHubRestClient("example/project", None, self.config)
            self.assertEqual(client.create_comment(42, "Possible duplicate"), 123)
            self.assertEqual(opener.open.call_count, 2)
            sleep.assert_called_once_with(1.0)

    def test_config_validation_and_historical_audit_reports(self) -> None:
        repo_cfg_path = PACKAGE_ROOT.parents[1] / ".github" / "duplix.toml"
        if repo_cfg_path.is_file():
            loaded = load_config(repo_cfg_path)
            self.assertEqual(loaded.comments.duplicate_label, "possible duplicate")
            self.assertEqual(loaded.thresholds.max_matches, 3)

        with self.assertRaises(DuplixConfigError):
            parse_config_mapping({"thresholds": {"comment_confidence": 1.5}})
        with self.assertRaises(DuplixConfigError):
            parse_config_mapping({"thresholds": {"max_matches": 5}})
        with self.assertRaises(DuplixConfigError):
            parse_config_mapping({"thresholds": {"comment_confidence": 0.55, "related_confidence": 0.70}})

        i1 = _make_issue(701, "Equalizer preset resets when switching tracks", "Preset drops to flat.")
        i2 = _make_issue(
            702,
            "Equalizer preset resets when switching tracks",
            "Preset drops to flat on next song.",
            labels=frozenset({"duplicate"}),
        )
        gateway = FakeIssueGateway([i1, i2])
        engine = DuplixEngine(self.config, gateway, now_utc=self.now)
        audit = engine.audit_historical_issues(max_issues=10)
        self.assertEqual(audit.evaluated_count, 2)
        self.assertEqual(audit.matched_count, 1)
        self.assertEqual(audit.known_duplicate_hits, 1)

        with tempfile.TemporaryDirectory() as tmp:
            md_path, json_path = write_evaluation_reports(
                Path(tmp),
                audit.outcomes,
                repository="LUC4N3X/Levyra-deepsound",
            )
            self.assertTrue(md_path.is_file())
            self.assertTrue(json_path.is_file())
            parsed_report = json.loads(json_path.read_text(encoding="utf-8"))
            self.assertEqual(parsed_report["matched_count"], 1)

    def test_pull_requests_bots_and_excluded_labels_are_skipped(self) -> None:
        pr_payload = {
            "id": 1,
            "number": 801,
            "title": "Fix equalizer",
            "body": "PR body",
            "state": "open",
            "pull_request": {"url": "https://api.github.com/repos/x/y/pulls/801"},
        }
        pr_record = parse_issue_payload(pr_payload)
        assert pr_record is not None
        self.assertTrue(pr_record.is_pull_request)

        bot_issue = _make_issue(
            802, "Automated report", "Body", author_login="renovate[bot]", author_type="Bot"
        )
        pinned_issue = _make_issue(803, "Known issues", "Body", labels=frozenset({"pinned"}))
        engine = DuplixEngine(self.config, now_utc=self.now)
        self.assertEqual(engine.check_target_exclusion(pr_record), "pull_request")
        self.assertEqual(engine.check_target_exclusion(bot_issue), "bot_author")
        self.assertEqual(engine.check_target_exclusion(pinned_issue), "excluded_label")
        closed_issue = _make_issue(804, "Equalizer on restart", "Preset resets on launch.", state="closed")
        audit = engine.audit_historical_issues(corpus=[pr_record, bot_issue, pinned_issue, closed_issue])
        self.assertEqual([outcome.target_issue.number for outcome in audit.outcomes], [804])

    def test_global_dry_run_takes_precedence_over_a_live_dispatch(self) -> None:
        earlier = _make_issue(890, "Playback freezes after Bluetooth disconnect", "The timer also freezes.")
        later = replace(earlier, issue_id=100891, number=891)
        gateway = FakeIssueGateway([earlier, later])
        config = replace(self.config, comments=replace(self.config.comments, dry_run=True))
        engine = DuplixEngine(config, gateway, now_utc=self.now)

        outcome = engine.triage_single_issue(later.number, dry_run=False)
        self.assertEqual(outcome.action, "would_flag")
        self.assertTrue(all(result.dry_run for result in engine.scan_open_issues(dry_run=False)))
        self.assertEqual(gateway.created_comments, [])
        self.assertEqual(gateway.added_labels, [])

    def test_bulk_scan_respects_comment_budget_and_event_filter_skips_label_edits(self) -> None:
        canonical = _make_issue(
            900,
            "Downloaded songs disappear from offline library after SD card remount",
            "Offline tracks saved on external storage vanish from library after reboot.",
            state="open",
        )
        dup_a = _make_issue(
            901,
            "Downloaded songs disappear from offline library after SD card remount",
            "Offline tracks saved on external storage vanish from library after phone restart.",
            state="open",
        )
        dup_b = _make_issue(
            902,
            "Downloaded songs disappear from offline library after SD card remount",
            "Offline tracks saved on external storage vanish from library after rebooting device.",
            state="open",
        )
        budget_cfg = replace(
            self.config,
            comments=replace(self.config.comments, max_comments_per_run=1),
        )
        unmatched = _make_issue(
            899, "Wrong language in setup wizard", "Changing locale restores Japanese strings."
        )
        previous_comment = IssueComment(4000, COMMENT_MARKER, "github-actions[bot]", "Bot")
        gateway = FakeIssueGateway(
            [canonical, dup_a, dup_b, unmatched], comments={unmatched.number: [previous_comment]}
        )
        engine = DuplixEngine(budget_cfg, gateway, now_utc=self.now)
        outcomes = engine.scan_open_issues(max_issues=10, dry_run=False)

        self.assertEqual(len(outcomes), 4)
        self.assertEqual(len(gateway.created_comments), 1)
        self.assertEqual(gateway.updated_comments, [])
        self.assertTrue(outcomes[-1].dry_run)

        with tempfile.TemporaryDirectory() as tmp:
            ev_file = Path(tmp) / "event.json"
            ev_file.write_text(
                json.dumps({"action": "edited", "issue": {"number": 42}, "changes": {}}),
                encoding="utf-8",
            )
            num, reason = _event_issue_number_and_should_run(str(ev_file))
            self.assertEqual(num, 42)
            self.assertEqual(reason, "metadata_only_edit")

            ev_file.write_text(
                json.dumps(
                    {
                        "action": "edited",
                        "issue": {"number": 42},
                        "changes": {"body": {"from": "old"}},
                    }
                ),
                encoding="utf-8",
            )
            num2, reason2 = _event_issue_number_and_should_run(str(ev_file))
            self.assertEqual(num2, 42)
            self.assertEqual(reason2, "")

    def test_classification_label_events_trigger_triage_only_for_relevant_labels(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            event_file = Path(tmp) / "event.json"
            for action in ("labeled", "unlabeled"):
                for name in ("bug", "feature request", "enhancement", "Feature Request"):
                    with self.subTest(action=action, label=name):
                        event_file.write_text(json.dumps({
                            "action": action, "issue": {"number": 42}, "label": {"name": name},
                        }), encoding="utf-8")
                        self.assertEqual(_event_issue_number_and_should_run(str(event_file)), (42, ""))
                for label in ({"name": "possible duplicate"}, {"name": "documentation"}, {}, None, {"name": 1}):
                    with self.subTest(action=action, label=label):
                        event_file.write_text(json.dumps({
                            "action": action, "issue": {"number": 42}, "label": label,
                        }), encoding="utf-8")
                        self.assertEqual(
                            _event_issue_number_and_should_run(str(event_file)), (42, "unrelated_label_change")
                        )

    def test_reclassification_retracts_existing_duplicate_flag(self) -> None:
        title = "Playlist import skips saved tracks"
        body = "Importing a playlist from a music account skips saved tracks with matching metadata."
        canonical = _make_issue(41, title, body, labels=frozenset({"bug"}))
        target = _make_issue(42, title, body)
        gateway = FakeIssueGateway([canonical, target])
        engine = DuplixEngine(self.config, gateway, now_utc=self.now)

        first = engine.triage_single_issue(42)
        self.assertTrue(first.label_applied)
        self.assertTrue(first.comment_created)
        gateway.issues[42] = replace(
            gateway.issues[42], labels=gateway.issues[42].labels | {"feature request"}
        )
        second = engine.triage_single_issue(42)
        self.assertEqual(second.action, "retracted")
        self.assertTrue(second.label_removed)
        self.assertTrue(second.comment_updated)
        self.assertNotIn("possible duplicate", gateway.issues[42].labels)
        self.assertIn("feature request", gateway.issues[42].labels)
        self.assertEqual(gateway.issues[42].state, "open")

    def test_spanish_and_russian_cross_lingual_matching_and_platform_separation(self) -> None:
        en_bt = _make_issue(
            950,
            "Audio stays silent when skipping tracks with bluetooth headphones",
            "Skipping songs while connected to bluetooth headphones leaves playback muted.",
            state="open",
        )
        es_bt = _make_issue(
            951,
            "El sonido queda en silencio al saltar canciones con auriculares bluetooth",
            "Durante la reproduccion con auriculares bluetooth al saltar pista queda mudo.",
            state="open",
        )
        ru_bt = _make_issue(
            952,
            "Тишина при воспроизведении когда пропускает трек через bluetooth наушники",
            "После переключения трека через bluetooth наушники воспроизведение идет но тишина.",
            state="open",
        )
        engine = DuplixEngine(self.config, now_utc=self.now)
        es_matches = engine.evaluate_issue(es_bt, [en_bt])
        ru_matches = engine.evaluate_issue(ru_bt, [en_bt])
        self.assertEqual(len(es_matches), 1)
        self.assertEqual(es_matches[0].issue.number, 950)
        self.assertEqual(len(ru_matches), 1)
        self.assertEqual(ru_matches[0].issue.number, 950)

        win_issue = _make_issue(
            960,
            "Window border flickers when resizing player",
            "### Platform\nWindows Desktop\n### Problem description\nResizing window border flickers.",
        )
        and_issue = _make_issue(
            961,
            "Navigation bar flickers when rotating screen",
            "### Platform\nAndroid\n### Problem description\nRotating phone screen flickers.",
        )
        self.assertEqual(engine.evaluate_issue(and_issue, [win_issue]), ())

    def test_core_package_remains_portable_and_repo_agnostic(self) -> None:
        duplix_pkg = PACKAGE_ROOT / "duplix"
        for py_file in sorted(duplix_pkg.glob("*.py")):
            source_lower = py_file.read_text(encoding="utf-8").casefold()
            self.assertNotIn("levyra", source_lower, f"{py_file.name} must remain repo-agnostic")


if __name__ == "__main__":
    unittest.main()
