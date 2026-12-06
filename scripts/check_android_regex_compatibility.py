#!/usr/bin/env python3
"""Reject host-only Java regex features, including inline ``(?U)``, before Android builds."""

from __future__ import annotations

import re
import sys
from pathlib import Path

SOURCE_ROOTS = (
    Path("app/src/main"),
    Path("providers/youtube/player-analysis/src/main"),
    Path("modules/nexus/src/main"),
)
SOURCE_ROOT_PATTERNS = ("providers/*/android/src/main", "skins/*/src/main")
SOURCE_SUFFIXES = {".kt", ".java"}
INLINE_FLAGS = re.compile(r"\(\?([idmsuxU-]+)(?::|\))")
UNSUPPORTED_CONSTANTS = (
    "Pattern.CANON_EQ",
    "Pattern.UNICODE_CHARACTER_CLASS",
)


def strip_comments(text: str) -> str:
    output: list[str] = []
    index = 0
    state = "code"
    while index < len(text):
        if state == "code":
            if text.startswith("//", index):
                output.extend((" ", " "))
                index += 2
                state = "line_comment"
            elif text.startswith("/*", index):
                output.extend((" ", " "))
                index += 2
                state = "block_comment"
            elif text.startswith('"""', index):
                output.append('"""')
                index += 3
                state = "triple_string"
            elif text[index] == '"':
                output.append(text[index])
                index += 1
                state = "string"
            elif text[index] == "'":
                output.append(text[index])
                index += 1
                state = "char"
            else:
                output.append(text[index])
                index += 1
        elif state == "line_comment":
            if text[index] == "\n":
                output.append("\n")
                state = "code"
            else:
                output.append(" ")
            index += 1
        elif state == "block_comment":
            if text.startswith("*/", index):
                output.extend((" ", " "))
                index += 2
                state = "code"
            else:
                output.append("\n" if text[index] == "\n" else " ")
                index += 1
        elif state == "triple_string":
            if text.startswith('"""', index):
                output.append('"""')
                index += 3
                state = "code"
            else:
                output.append(text[index])
                index += 1
        else:
            current = text[index]
            output.append(current)
            index += 1
            if current == "\\" and index < len(text):
                output.append(text[index])
                index += 1
            elif state == "string" and current == '"':
                state = "code"
            elif state == "char" and current == "'":
                state = "code"
    return "".join(output)


def main() -> int:
    findings: list[str] = []
    roots = [*SOURCE_ROOTS, *(root for pattern in SOURCE_ROOT_PATTERNS for root in sorted(Path().glob(pattern)))]
    for root in roots:
        if not root.exists():
            continue
        for path in root.rglob("*"):
            if path.suffix not in SOURCE_SUFFIXES:
                continue
            source = strip_comments(path.read_text(encoding="utf-8"))
            for line_number, line in enumerate(source.splitlines(), start=1):
                for match in INLINE_FLAGS.finditer(line):
                    if "U" in match.group(1):
                        findings.append(
                            f"{path}:{line_number}: Android does not support the inline Unicode "
                            f"character-class flag: {match.group(0)}"
                        )
                for constant in UNSUPPORTED_CONSTANTS:
                    if constant in line:
                        findings.append(
                            f"{path}:{line_number}: Android does not support {constant}."
                        )

    if findings:
        print("Android regex compatibility check failed:", file=sys.stderr)
        print("\n".join(f"- {finding}" for finding in findings), file=sys.stderr)
        return 1

    print("Android regex compatibility check passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
