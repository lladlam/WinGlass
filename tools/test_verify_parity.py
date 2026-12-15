import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from PIL import Image

from verify_parity import verify


class VerifyParityTest(unittest.TestCase):
    def setUp(self):
        self.temp = TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)

    def frame(self, label, platform, *, color=(80, 127, 50), theme="light", width=12):
        p = self.root / (label + ".png")
        Image.new("RGB", (width, 9), color).save(p)
        source = "adb-fixture-crop" if platform == "android" else "visible-client-window"
        p.with_suffix(".json").write_text(json.dumps(dict(schema=1, platform=platform, width=width,
            height=9, scale=1.0, colorEncoding="sdr-png", captureSource=source,
            scene="menu", state="open", theme=theme)))
        return p

    def test_delta_is_strict_and_reports_counts(self):
        a = self.frame("a", "windows")
        b = self.frame("b", "android", color=(80, 129, 50))
        self.assertFalse(verify(a, b, tolerance=1)["pass"])
        result = verify(a, b, tolerance=2)
        self.assertTrue(result["pass"])
        self.assertEqual(result["exact"], 0)
        self.assertEqual(result["max_channel_delta_8bit"], 2)
        self.assertEqual(result["pixels"], 108)

    def test_disagreed_theme_and_dimensions_are_not_normalized(self):
        a = self.frame("a", "windows")
        with self.assertRaisesRegex(ValueError, "theme"):
            verify(a, self.frame("b", "android", theme="dark"))
        with self.assertRaisesRegex(ValueError, "width"):
            verify(a, self.frame("c", "android", width=13))

    def test_local_capture_is_never_accepted_as_windows(self):
        a = self.frame("a", "linux")
        with self.assertRaisesRegex(ValueError, "platform"):
            verify(a, self.frame("b", "android"))
        result = verify(a, a, allow_local=True)
        self.assertEqual(result["mode"], "local-comparator-check")
        self.assertTrue(result["pass"])


if __name__ == "__main__":
    unittest.main()
