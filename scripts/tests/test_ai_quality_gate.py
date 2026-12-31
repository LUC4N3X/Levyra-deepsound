from __future__ import annotations

import subprocess
import tempfile
import unittest
from pathlib import Path
from unittest import mock

from scripts.ai_quality_gate import (
    build_commands,
    classify_changes,
    collect_patch,
    forbidden_path_findings,
    gradle_wrapper,
    LEVYRA_APP_PATH,
    levyra_app_growth_findings,
    levyra_app_numstat,
    moved_into_lower_layer_findings,
    numstat_binary_paths,
    scan_added_lines,
    scan_patch,
)
from scripts.validate_agent_config import missing_skill_references
from scripts.validate_codex_hooks import main as validate_codex_hooks


class AiQualityGateTest(unittest.TestCase):
    def test_classifies_platform_changes(self) -> None:
        android = classify_changes({"app/src/main/java/example.kt"})
        desktop = classify_changes({"desktop/src/main/kotlin/example.kt"})
        extractor = classify_changes({"providers/youtube/extractor/src/Test.kt"})

        self.assertTrue(android.android)
        self.assertFalse(android.desktop)
        self.assertTrue(desktop.desktop)
        self.assertTrue(extractor.extractor)

    def test_provider_and_skin_sources_select_android(self) -> None:
        for path in (
            "providers/jiosaavn/android/src/main/java/example.kt",
            "providers/youtube/android/src/test/java/example.kt",
            "skins/atelier/src/main/java/example.kt",
        ):
            kinds = classify_changes({path})
            self.assertTrue(kinds.android, path)
            self.assertFalse(kinds.extractor, path)
        self.assertFalse(classify_changes({"providers/jiosaavn/sync/config.json"}).android)

    def test_numstat_binary_paths_use_rename_destination_only(self) -> None:
        output = (
            "-\t-\tdocs/before => after.png\0"
            "-\t-\tdocs/{draft => final}.png\0"
            "3\t1\tREADME.md\0"
            "-\t-\t\0third_party/LevyraExtractor/gradle/wrapper/gradle-wrapper.jar\0"
            "providers/youtube/extractor/gradle/wrapper/gradle-wrapper.jar\0"
            "2\t2\t\0old.kt\0new.kt\0"
        )
        self.assertEqual(
            [
                "docs/before => after.png",
                "docs/{draft => final}.png",
                "providers/youtube/extractor/gradle/wrapper/gradle-wrapper.jar",
            ],
            numstat_binary_paths(output),
        )

    def test_numstat_binary_paths_keep_literal_backslashes(self) -> None:
        self.assertEqual(
            ["docs\\approved.png"],
            numstat_binary_paths("-\t-\tdocs\\approved.png\0"),
        )

    def test_root_gradle_change_does_not_select_independent_desktop(self) -> None:
        kinds = classify_changes({"settings.gradle.kts"})

        self.assertTrue(kinds.android)
        self.assertFalse(kinds.desktop)
        self.assertTrue(kinds.extractor)

    def test_rejects_sensitive_and_generated_paths(self) -> None:
        findings = forbidden_path_findings(
            {"local.properties", "app/release.jks", "app/build/output.apk"},
            allowlist=set(),
        )

        self.assertEqual(3, len(findings))

    def test_allowlist_is_exact(self) -> None:
        findings = forbidden_path_findings(
            {"app/release.jks", "other/release.jks"},
            allowlist={"app/release.jks"},
        )

        self.assertEqual(["signing/private-key file changed: other/release.jks"], findings)

    def test_detects_conflicts_and_credentials(self) -> None:
        credential = "real" + "-production-key-123"
        findings = scan_added_lines(
            ["<<<<<<< HEAD", "api_" + f'key = "{credential}"'],
            "fixture",
        )

        self.assertEqual(2, len(findings))

    def test_levyra_app_may_shrink_but_not_grow(self) -> None:
        path = "app/src/main/java/com/luc4n3x/levyra/ui/LevyraApp.kt"

        self.assertEqual([], levyra_app_growth_findings(""))
        self.assertEqual([], levyra_app_growth_findings(f"5\t5\t{path}\n"))
        findings = levyra_app_growth_findings(f"6\t5\t{path}\n")
        self.assertEqual(1, len(findings))
        self.assertIn("move at least 1 line(s) out", findings[0])
        self.assertEqual(1, len(levyra_app_growth_findings(f"6\t5\t{path}\n5\t5\t{path}\n7\t5\t{path}\n")))
        self.assertIn("grew by 2 line(s)", levyra_app_growth_findings(f"6\t5\t{path}\n7\t5\t{path}\n")[0])

    def test_levyra_app_growth_checks_the_tree_being_committed(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            app = root / LEVYRA_APP_PATH
            app.parent.mkdir(parents=True)

            def git(*args: str) -> str:
                return subprocess.run(
                    ("git", "-c", "user.name=gate", "-c", "user.email=gate@example.invalid", *args),
                    cwd=root, check=True, capture_output=True, text=True,
                ).stdout.strip()

            def growth() -> list[str]:
                with mock.patch("scripts.ai_quality_gate.ROOT", root):
                    return levyra_app_growth_findings(levyra_app_numstat(base))

            git("init", "-q")
            app.write_text("a\nb\nc\n", encoding="utf-8")
            git("add", ".")
            git("commit", "-qm", "base")
            base = git("rev-parse", "HEAD")

            app.write_text("a\nb\nc\nd\n", encoding="utf-8")
            git("commit", "-qam", "grow")
            app.write_text("a\nb\nc\n", encoding="utf-8")
            git("add", ".")
            self.assertEqual([], growth())

            git("reset", "-q", "--hard", base)
            app.write_text("a\nb\nc\nd\n", encoding="utf-8")
            git("add", ".")
            app.write_text("a\nb\n", encoding="utf-8")
            self.assertEqual(1, len(growth()))

    def test_a_file_moved_into_a_lower_layer_keeps_its_imports_checked(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            package = "app/src/main/java/com/luc4n3x/levyra"
            for layer in ("ui", "player"):
                (root / package / layer).mkdir(parents=True)
            body = "".join(f"val line{n} = {n}\n" for n in range(20))
            source = "\nimport com.luc4n3x.levyra.viewmodel.LevyraViewModel\n\n" + body
            (root / package / "ui/Helper.kt").write_text("package com.luc4n3x.levyra.ui\n" + source, encoding="utf-8")
            (root / package / "player/Old.kt").write_text("package com.luc4n3x.levyra.player\n" + source, encoding="utf-8")

            def git(*args: str) -> str:
                return subprocess.run(
                    ("git", "-c", "user.name=gate", "-c", "user.email=gate@example.invalid", *args),
                    cwd=root, check=True, capture_output=True, text=True,
                ).stdout.strip()

            def findings() -> list[str]:
                with mock.patch("scripts.ai_quality_gate.ROOT", root):
                    return scan_patch(collect_patch(base)) + moved_into_lower_layer_findings(base)

            git("init", "-q")
            git("add", ".")
            git("commit", "-qm", "base")
            base = git("rev-parse", "HEAD")
            git("mv", f"{package}/player/Old.kt", f"{package}/player/Renamed.kt")
            self.assertEqual([], findings())

            git("mv", f"{package}/ui/Helper.kt", f"{package}/player/Hélper.kt")
            self.assertEqual(1, len(findings()))
            git("commit", "-qm", "move")
            self.assertEqual(1, len(findings()))
            (root / package / "player/Nuovoè.kt").write_text(source, encoding="utf-8")
            git("add", ".")
            self.assertEqual(2, len(findings()))

    def test_lower_layers_cannot_import_ui_or_view_models(self) -> None:
        root = "app/src/main/java/com/luc4n3x/levyra"
        view_model = ["import com.luc4n3x.levyra.viewmodel.LevyraViewModel"]
        screen = ["import com.luc4n3x.levyra.ui.home.HomeScreen"]

        provider = "providers/youtube/android/src/main/java/com/luc4n3x/levyra"
        spaced = ["import  com.luc4n3x.levyra.viewmodel.LevyraViewModel", "import\tcom.luc4n3x.levyra.ui.home.HomeScreen"]

        for layer in ("data", "domain", "player"):
            self.assertEqual(1, len(scan_added_lines(view_model, f"{root}/{layer}/Sample.kt")))
            self.assertEqual(1, len(scan_added_lines(screen, f"{root}/{layer}/Sample.kt")))
            self.assertEqual(1, len(scan_added_lines(view_model, f"{provider}/{layer}/Sample.kt")))
            for variant in ("fdroid", "upstream"):
                path = f"app/src/{variant}/java/com/luc4n3x/levyra/{layer}/Sample.kt"
                self.assertEqual(1, len(scan_added_lines(view_model, path)))
            self.assertEqual(2, len(scan_added_lines(spaced, f"{root}/{layer}/Sample.kt")))
        self.assertEqual([], scan_added_lines(view_model, f"{root}/ui/Sample.kt"))
        self.assertEqual(
            [], scan_added_lines(["import com.luc4n3x.levyra.ui.i18n.LevyraStrings"], f"{root}/data/Sample.kt")
        )

    def test_allows_synthetic_ci_credentials(self) -> None:
        findings = scan_added_lines(
            ['password = "levyra_ci_test_password"', 'token = "${TOKEN}"'],
            "fixture",
        )

        self.assertEqual([], findings)

    def test_does_not_treat_word_fragment_as_synthetic(self) -> None:
        candidate = "la" + "test-production-secret"
        findings = scan_added_lines(
            ["pass" + f'word = "{candidate}"'],
            "fixture",
        )

        self.assertEqual(1, len(findings))

    def test_allows_token_identifiers_and_kotlin_type_annotations(self) -> None:
        findings = scan_added_lines(
            [
                "val normalizedToken = normalizedReleaseArtist(token)",
                "return referenceNames.all(normalizedToken::contains)",
                "private fun label(token: String): Boolean = token.isNotBlank()",
            ],
            "fixture",
        )

        self.assertEqual([], findings)

    def test_still_detects_standalone_token_assignments(self) -> None:
        credential = "real" + "-production-token-123"
        findings = scan_added_lines(
            [
                f'{"to" + "ken"} = "{credential}"',
                f'{"api" + "_" + "key"}: "{credential}"',
            ],
            "fixture",
        )

        self.assertEqual(2, len(findings))

    def test_allows_unquoted_code_expressions(self) -> None:
        findings = scan_added_lines(
            [
                "JSValue ret, err, " + "to" + "ken = JS_UNDEFINED;",
                "fre->" + "to" + "ken = js_dup(value);",
                "JSValueConst " + "to" + "ken = argv[0];",
            ],
            "vendor/engine/engine.c",
        )

        self.assertEqual([], findings)

    def test_still_detects_unquoted_property_credentials(self) -> None:
        credential = "real" + "productiontoken123"
        findings = scan_added_lines(
            [f'{"to" + "ken"}={credential}', f'{"to" + "ken"} = "{credential}";'],
            "fixture",
        )

        self.assertEqual(2, len(findings))

    def test_code_expression_exemption_is_limited_to_quoted_literal_languages(self) -> None:
        credential = "real" + "productiontoken123"
        patch = (
            "+++ b/scripts/deploy.sh\n"
            f'+{"pass" + "word"}={credential};\n'
            "+++ b/providers/youtube/js-runtime/src/main/cpp/bridge.c\n"
            f'+{"to" + "ken"} = js_dup(value);\n'
            f'+{"to" + "ken"} = "{credential}";\n'
        )

        findings = scan_patch(patch)

        self.assertEqual(2, len(findings))
        self.assertTrue(findings[0].startswith("scripts/deploy.sh:1:"))
        self.assertTrue(findings[1].startswith("providers/youtube/js-runtime/src/main/cpp/bridge.c:2:"))

    def test_still_detects_credentials_inside_string_literals(self) -> None:
        credential = "real" + "productionpassword123"
        findings = scan_added_lines(
            [f'String config = "{"pass" + "word"}={credential};";'],
            "app/src/main/java/App.java",
        )

        self.assertEqual(1, len(findings))

    def test_openclaw_agent_ids_are_not_native_skill_requirements(self) -> None:
        self.assertEqual(
            [],
            missing_skill_references(
                {"levyra-ci", "levyra-reviewer", "levyra-worker"},
                set(),
            ),
        )

    def test_unknown_documented_skill_still_fails_validation(self) -> None:
        self.assertEqual(
            ["levyra-missing-skill"],
            missing_skill_references({"levyra-missing-skill"}, set()),
        )

    def test_fast_gate_includes_persistent_memory_validation(self) -> None:
        commands, blocked = build_commands(
            {"AGENTS.md"},
            "fast",
            python="python",
        )
        labels = {command.label for command in commands}

        self.assertEqual([], blocked)
        self.assertIn("Validate claude-mem integration", labels)
        self.assertIn("Validate Matt skills integration", labels)

    def test_codex_startup_hook_contract_is_valid(self) -> None:
        self.assertEqual(0, validate_codex_hooks())

    def test_full_android_profile_adds_tests_lint_and_compile(self) -> None:
        commands, blocked = build_commands(
            {"app/src/main/java/example.kt"},
            "full",
            python="python",
        )
        labels = {command.label for command in commands}

        self.assertEqual([], blocked)
        self.assertIn("Check Android runtime compatibility", labels)
        self.assertIn("Run all Android unit tests", labels)
        self.assertIn("Run Android release lint", labels)
        self.assertIn("Compile unsigned F-Droid release", labels)

    def test_fast_android_profile_skips_heavy_gradle_checks(self) -> None:
        commands, blocked = build_commands(
            {"app/src/main/java/example.kt"},
            "fast",
            python="python",
        )
        labels = {command.label for command in commands}

        self.assertEqual([], blocked)
        self.assertNotIn("Run all Android unit tests", labels)

    def test_extraction_core_changes_select_standalone_and_android_validation(self) -> None:
        paths = {"providers/youtube/player-analysis/src/main/kotlin/example.kt"}
        kinds = classify_changes(paths)
        commands, blocked = build_commands(paths, "full", python="python")
        core_command = next(command for command in commands if command.label == "Run extraction core tests")

        self.assertTrue(kinds.android)
        self.assertFalse(kinds.desktop)
        self.assertFalse(kinds.extractor)
        self.assertEqual([], blocked)
        self.assertEqual(
            (gradle_wrapper(), "-p", "providers/youtube/player-analysis", "--no-daemon", "test"),
            core_command.argv,
        )
        self.assertIn("Run all Android unit tests", {command.label for command in commands})

    def test_full_desktop_profile_uses_desktop_project_directory(self) -> None:
        """The full gate must invoke the Desktop wrapper in the Desktop project."""
        commands, blocked = build_commands(
            {"desktop/app/src/main/kotlin/example.kt"},
            "full",
            python="python",
        )
        desktop_command = next(
            command for command in commands if command.label == "Run Desktop checks and assembly"
        )

        self.assertEqual([], blocked)
        self.assertEqual(gradle_wrapper("desktop"), desktop_command.argv[0])
        self.assertEqual(("-p", "desktop", "check", "assemble"), desktop_command.argv[-4:])


if __name__ == "__main__":
    unittest.main()
