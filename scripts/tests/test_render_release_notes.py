from __future__ import annotations

import tempfile
import unittest
from pathlib import Path

from scripts import render_release_notes


EXPECTED_FOOTER = """## Support development

Levyra is free, open source and ad-free. If you enjoy the app, consider supporting its development ❤️

- ❤️ [GitHub Sponsors](https://github.com/sponsors/LUC4N3X)
- ☕ [Ko-fi](https://ko-fi.com/luc4n3x)
- 🍵 [Buy Me a Coffee](https://buymeacoffee.com/luc4n3x)
"""


class RenderReleaseNotesTest(unittest.TestCase):
    def test_canonical_footer_matches_expected_markdown(self) -> None:
        footer = render_release_notes.DEFAULT_FOOTER.read_text(encoding="utf-8")
        self.assertEqual(render_release_notes.normalize_newlines(footer), EXPECTED_FOOTER)

    def test_appends_footer_without_modifying_existing_changelog(self) -> None:
        notes = "# Levyra 3.2.10\n\n## Final note\n\nExisting release text.\n"
        rendered = render_release_notes.append_support_section(notes, EXPECTED_FOOTER)

        self.assertTrue(rendered.startswith(notes + "\n"))
        self.assertEqual(rendered, notes + "\n" + EXPECTED_FOOTER)
        self.assertEqual(render_release_notes.count_support_sections(rendered), 1)

    def test_avoids_duplication_when_section_already_present(self) -> None:
        notes = (
            "# Levyra 3.2.10\n\n"
            "## Final note\n\n"
            "Existing release text.\n\n"
            + EXPECTED_FOOTER
        )
        rendered = render_release_notes.append_support_section(notes, EXPECTED_FOOTER)

        self.assertEqual(rendered, notes)
        self.assertEqual(render_release_notes.count_support_sections(rendered), 1)

    def test_avoids_duplication_case_insensitively(self) -> None:
        notes = (
            "# Levyra 3.2.10\n\n"
            "## Final note\n\n"
            "Existing release text.\n\n"
            "### Support Development\n\n"
            "Custom support text.\n"
        )
        rendered = render_release_notes.append_support_section(notes, EXPECTED_FOOTER)

        self.assertEqual(rendered, notes)
        self.assertEqual(render_release_notes.count_support_sections(rendered), 1)

    def test_ignores_heading_inside_fenced_code_block(self) -> None:
        notes = (
            "# Levyra 3.2.10\n\n"
            "```markdown\n"
            "## Support development\n"
            "```\n"
        )
        rendered = render_release_notes.append_support_section(notes, EXPECTED_FOOTER)

        self.assertEqual(rendered, notes + "\n" + EXPECTED_FOOTER)
        self.assertEqual(render_release_notes.count_support_sections(rendered), 1)

    def test_is_idempotent_across_repeated_renders(self) -> None:
        notes = "# Levyra 3.2.10\n\n## Final note\n\nExisting release text.\r\n"
        first = render_release_notes.append_support_section(notes, EXPECTED_FOOTER)
        second = render_release_notes.append_support_section(first, EXPECTED_FOOTER)

        self.assertEqual(first, second)
        self.assertNotIn("\r", second)

    def test_rejects_duplicate_support_sections_in_source(self) -> None:
        notes = (
            "# Levyra 3.2.10\n\n"
            "## Support development\n\nFirst\n\n"
            "## Support development\n\nSecond\n"
        )
        with self.assertRaises(render_release_notes.ReleaseNotesError):
            render_release_notes.append_support_section(notes, EXPECTED_FOOTER)

    def test_rejects_empty_notes_or_invalid_footer(self) -> None:
        with self.assertRaises(render_release_notes.ReleaseNotesError):
            render_release_notes.append_support_section("   \n", EXPECTED_FOOTER)
        with self.assertRaises(render_release_notes.ReleaseNotesError):
            render_release_notes.append_support_section("# Levyra 3.2.10\n", "## Other\n")

    def test_cli_renders_current_repository_release_notes(self) -> None:
        with tempfile.TemporaryDirectory() as tmpdir:
            output = Path(tmpdir) / "rendered.md"
            exit_code = render_release_notes.main(
                [
                    "--notes",
                    str(render_release_notes.DEFAULT_NOTES),
                    "--footer",
                    str(render_release_notes.DEFAULT_FOOTER),
                    "--output",
                    str(output),
                ]
            )
            self.assertEqual(exit_code, 0)
            rendered = output.read_text(encoding="utf-8")
            original = render_release_notes.normalize_newlines(
                render_release_notes.DEFAULT_NOTES.read_text(encoding="utf-8")
            ).rstrip("\n")
            self.assertTrue(rendered.startswith(original + "\n\n"))
            self.assertTrue(rendered.endswith(EXPECTED_FOOTER))
            self.assertEqual(render_release_notes.count_support_sections(rendered), 1)


if __name__ == "__main__":
    unittest.main()
