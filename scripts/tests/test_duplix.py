"""Repository quality-gate bridge for the standalone DupliX test suite."""

from __future__ import annotations

import importlib.util
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DUPLIX_ROOT = ROOT / "tools" / "duplix"
STANDALONE_TEST_FILE = DUPLIX_ROOT / "tests" / "test_duplix.py"

if str(DUPLIX_ROOT) not in sys.path:
    sys.path.insert(0, str(DUPLIX_ROOT))

_spec = importlib.util.spec_from_file_location("duplix_standalone_tests", STANDALONE_TEST_FILE)
if _spec is None or _spec.loader is None:
    raise RuntimeError(f"Unable to load standalone DupliX tests from {STANDALONE_TEST_FILE}")
_module = importlib.util.module_from_spec(_spec)
sys.modules["duplix_standalone_tests"] = _module
_spec.loader.exec_module(_module)

DuplixTestSuite = _module.DuplixTestSuite

__all__ = ["DuplixTestSuite"]

if __name__ == "__main__":
    unittest.main()
