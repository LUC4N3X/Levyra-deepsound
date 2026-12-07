#!/usr/bin/env python3
"""Render GitHub release notes with Levyra's permanent Support development footer."""

from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
DEFAULT_NOTES = ROOT / "docs" / "RELEASE_NOTES.md"
DEFAULT_FOOTER = ROOT / ".github" / "RELEASE_SUPPORT_FOOTER.md"
SUPPORT_HEADING = "## Support development"
SUPPORT_HEADING_PATTERN = re.compile(
    r"^\s{0,3}#{1,6}[ \t]+support[ \t]+development[ \t]*#*$",
    re.IGNORECASE,
)
FENCE_PATTERN = re.compile(r"^\s{0,3}(`{3,}|~{3,})")


class ReleaseNotesError(ValueError):
    """Raised when release notes or support footer inputs are invalid."""


def normalize_newlines(text: str) -> str:
    return text.replace("\r\n", "\n").replace("\r", "\n")


def count_support_sections(markdown: str) -> int:
    count = 0
    fence_char = ""
    fence_len = 0
    for line in normalize_newlines(markdown).split("\n"):
        fence_match = FENCE_PATTERN.match(line)
        if fence_match:
            marker = fence_match.group(1)
            if not fence_char:
                fence_char = marker[0]
                fence_len = len(marker)
                continue
            if marker[0] == fence_char and len(marker) >= fence_len and not line[fence_match.end():].strip():
                fence_char = ""
                fence_len = 0
                continue
        if not fence_char and SUPPORT_HEADING_PATTERN.match(line):
            count += 1
    return count


def append_support_section(notes_text: str, footer_text: str) -> str:
    normalized_notes = normalize_newlines(notes_text)
    if not normalized_notes.strip():
        raise ReleaseNotesError("Release notes must not be empty.")

    normalized_footer = normalize_newlines(footer_text).strip()
    if not normalized_footer or count_support_sections(normalized_footer) != 1:
        raise ReleaseNotesError(
            f"Support footer must contain exactly one {SUPPORT_HEADING!r} heading."
        )

    existing_count = count_support_sections(normalized_notes)
    if existing_count > 1:
        raise ReleaseNotesError(
            f"Release notes already contain {existing_count} {SUPPORT_HEADING!r} sections."
        )
    if existing_count == 1:
        return normalized_notes.rstrip("\n") + "\n"

    return normalized_notes.rstrip("\n") + "\n\n" + normalized_footer + "\n"


def render_release_notes(notes_path: Path, footer_path: Path) -> str:
    notes_text = notes_path.read_text(encoding="utf-8")
    footer_text = footer_path.read_text(encoding="utf-8")
    return append_support_section(notes_text, footer_text)


def write_exact_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", encoding="utf-8", newline="\n") as destination:
        destination.write(text)


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--notes", type=Path, default=DEFAULT_NOTES)
    parser.add_argument("--footer", type=Path, default=DEFAULT_FOOTER)
    parser.add_argument("--output", type=Path, help="Write rendered release notes to this file")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    try:
        rendered = render_release_notes(args.notes, args.footer)
        if args.output:
            write_exact_text(args.output, rendered)
        else:
            sys.stdout.write(rendered)
        return 0
    except (ReleaseNotesError, OSError) as error:
        print(f"Release notes rendering failed: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
