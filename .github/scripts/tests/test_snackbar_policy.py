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
            self.assertIsNone(re.search(r"\bToast\s*\.|android\.widget\.Toast\b", source), str(path))

    def test_snackbar_creation_is_centralized(self):
        for path in SOURCES.rglob("*"):
            if path.suffix not in {".java", ".kt"} or path.name == "SnavSnackbar.java":
                continue
            self.assertIsNone(re.search(r"\bSnackbar\s*\.\s*make\s*\(", path.read_text()), str(path))

    def test_feedback_does_not_create_overlay_windows(self):
        source = (SOURCES / "java/io/github/souhelin/snav/SnavSnackbar.java").read_text()
        self.assertNotIn("SYSTEM_ALERT_WINDOW", source)
        self.assertNotIn("WindowManager.LayoutParams", source)

    def test_retired_scaffolding_has_no_runtime_references(self):
        for name in ("SketchwareUtil", "FileUtil"):
            self.assertFalse((SOURCES / f"java/io/github/souhelin/snav/{name}.java").exists())
            for path in SOURCES.rglob("*"):
                if path.suffix in {".java", ".kt", ".xml"}:
                    self.assertIsNone(re.search(rf"\b{name}\b", path.read_text()), str(path))


if __name__ == "__main__":
    unittest.main()
