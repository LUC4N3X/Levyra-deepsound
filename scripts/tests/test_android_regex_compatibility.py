from __future__ import annotations

import contextlib
import io
import os
import tempfile
import unittest
from pathlib import Path

from scripts.check_android_regex_compatibility import main


class AndroidRegexCompatibilityTest(unittest.TestCase):
    def test_provider_and_skin_sources_are_scanned(self) -> None:
        with tempfile.TemporaryDirectory() as root:
            skin = Path(root, "skins/atelier/src/main/java/Skin.kt")
            provider = Path(root, "providers/jiosaavn/android/src/main/java/Provider.kt")
            for path, body in ((skin, 'val r = Regex("(?U)\\\\w+")\n'), (provider, "val f = Pattern.CANON_EQ\n")):
                path.parent.mkdir(parents=True)
                path.write_text(body, encoding="utf-8")
            previous = os.getcwd()
            errors = io.StringIO()
            try:
                os.chdir(root)
                with contextlib.redirect_stderr(errors):
                    result = main()
            finally:
                os.chdir(previous)
        self.assertEqual(1, result)
        self.assertIn("Skin.kt", errors.getvalue())
        self.assertIn("Provider.kt", errors.getvalue())


if __name__ == "__main__":
    unittest.main()
