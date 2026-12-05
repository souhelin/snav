"""Keep Android feedback on the shared Snackbar path (no device required)."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[3]
SOURCES = ROOT / "app/src/main"


class SnackbarPolicyTest(unittest.TestCase):
    def test_no_platform_toast_usage_in_application_sources(self):
        for path in SOURCES.rglob("*"):
            if path.suffix not in {".java", ".kt"}:
                continue
            source = path.read_text()
            # Legacy CustomToast method names are compatibility wrappers, not platform usage.
            self.assertIsNone(re.search(r"\bToast\s*\.|android\.widget\.Toast\b", source), str(path))

    def test_snackbar_creation_is_centralized(self):
        for path in SOURCES.rglob("*"):
            if path.suffix not in {".java", ".kt"} or path.name == "SnavSnackbar.java":
                continue
            self.assertIsNone(re.search(r"\bSnackbar\s*\.\s*make\s*\(", path.read_text()), str(path))

    def test_legacy_helpers_delegate_instead_of_creating_windows(self):
        source = (SOURCES / "java/io/github/souhelin/snav/SketchwareUtil.java").read_text()
        self.assertIn("SnavSnackbar.show(_context, _s,", source)
        self.assertNotIn("SYSTEM_ALERT_WINDOW", source)
        self.assertNotIn("WindowManager.LayoutParams", source)


if __name__ == "__main__":
    unittest.main()
