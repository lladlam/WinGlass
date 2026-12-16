import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from PIL import Image

from verify_motion_parity import verify_motion


class VerifyMotionParityTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.plan = self.write("plan.json", dict(schema=1, event="press", checkpoints=[
            dict(offsetUs=-17000, state="idle"),
            dict(offsetUs=17000, state="first-frame", mustChange=True),
            dict(offsetUs=66000, state="second-frame", mustChange=True),
        ]))

    def write(self, name, data):
        path = self.root / name
        path.write_text(json.dumps(data), encoding="utf-8")
        return path

    def track(self, platform, *, offsets=(-17000, 17000, 66000), values=(16, 25, 45),
              clock=4_010_231_300_000):
        frames = []
        for index, (name, offset, value) in enumerate(zip(("idle", "first-frame", "second-frame"), offsets, values)):
            stem = f"{platform}-{index}"
            Image.new("RGB", (8, 8), (value, 150, 130)).save(self.root / (stem + ".png"))
            self.write(stem + ".json", dict(schema=1, scene="menu", state=name, theme="light",
                width=8, height=8, scale=1.0, platform=platform, colorEncoding="sdr-png",
                captureSource="adb-fixture-crop" if platform == "android" else "visible-client-window"))
            frames.append(dict(png=stem + ".png", capturedUs=clock + offset))
        return self.write(platform + ".json", dict(schema=1, event="press", eventUs=clock, frames=frames))

    def test_independent_clocks_are_compared_relative_to_input(self):
        windows = self.track("windows")
        android = self.track("android", offsets=(-17120, 17160, 66800), clock=700_000_000)
        result = verify_motion(self.plan, windows, android)
        self.assertTrue(result["pass"])
        self.assertEqual([120, 160, 800], [row["skew_us"] for row in result["checkpoints"]])

    def test_frozen_sequence_fails_even_if_all_pixels_match(self):
        result = verify_motion(self.plan, self.track("windows", values=(16, 16, 16)),
                               self.track("android", values=(16, 16, 16)))
        self.assertFalse(result["pass"])
        self.assertTrue(all(row["pixel_pass"] for row in result["checkpoints"]))
        self.assertFalse(result["checkpoints"][1]["motion_pass"])

    def test_middle_frame_delta_fails_even_if_endpoints_match(self):
        result = verify_motion(self.plan, self.track("windows"), self.track("android", values=(16, 30, 45)))
        self.assertFalse(result["pass"])
        self.assertEqual([True, False, True], [row["pixel_pass"] for row in result["checkpoints"]])

    def test_rejects_missing_or_delayed_frame(self):
        windows = self.track("windows")
        with self.assertRaisesRegex(ValueError, "frame count"):
            verify_motion(self.plan, windows, self.track("android", values=(1, 2)))
        with self.assertRaisesRegex(ValueError, "invalid timing"):
            verify_motion(self.plan, windows, self.track("android", offsets=(-17000, 26000, 66000)))

    def test_fails_pair_skew_even_with_valid_individual_offsets(self):
        result = verify_motion(self.plan, self.track("windows", offsets=(-17000, 15000, 66000)),
                               self.track("android", offsets=(-17000, 19000, 66000)))
        self.assertFalse(result["pass"])
        self.assertFalse(result["checkpoints"][1]["timing_pass"])

    def test_local_capture_is_never_accepted_as_windows(self):
        linux = self.track("linux")
        with self.assertRaisesRegex(ValueError, "platform"):
            verify_motion(self.plan, linux, self.track("android"))
        result = verify_motion(self.plan, linux, linux, allow_local=True)
        self.assertTrue(result["pass"])
        self.assertEqual(result["mode"], "local-motion-comparator-check")

    def test_rejects_slow_capture_despite_midpoint_on_schedule(self):
        android = self.track("android")
        data = json.loads(android.read_text())
        frame = data["frames"][1]
        frame.update(captureBeforeUs=frame["capturedUs"] - 6000,
                     captureAfterUs=frame["capturedUs"] + 6000)
        android.write_text(json.dumps(data))
        with self.assertRaisesRegex(ValueError, "capture interval"):
            verify_motion(self.plan, self.track("windows"), android)

    def test_refuses_frame_outside_capture_directory(self):
        android = self.track("android")
        data = json.loads(android.read_text())
        data["frames"][1]["png"] = "../not-an-original.png"
        android.write_text(json.dumps(data))
        with self.assertRaisesRegex(ValueError, "local PNG"):
            verify_motion(self.plan, self.track("windows"), android)


if __name__ == "__main__":
    unittest.main()
