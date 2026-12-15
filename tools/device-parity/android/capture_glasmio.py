#!/usr/bin/env python3
"""Capture the live Glasmio fixture; reject wrong size, dim/fallback closed menu, and changing frames."""
import argparse
import io
import json
import subprocess
import time
from pathlib import Path

from PIL import Image, ImageChops

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--serial", help="ADB serial, required when more than one device is attached")
    parser.add_argument("--dark", action="store_true")
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    command = [args.adb] + (["-s", args.serial] if args.serial else [])
    component = "io.github.neoruaa.glasmio.sample/.MainActivity"
    theme = "dark" if args.dark else "light"
    paths = {state: args.output / f"Glasmio-Android-Menu-{theme}-{state}.png"
        for state in ("open", "closed")}
    for name in paths.values():
        for path in (name, name.with_suffix(".json")):
            if path.exists() or path.is_symlink():
                raise FileExistsError(f"Refusing to overwrite {path}")

    def adb(*extra):
        return subprocess.check_output(command + list(extra))

    def screenshot():
        capture = adb("exec-out", "screencap", "-p")
        img = Image.open(io.BytesIO(capture)).convert("RGB")
        if img.size != (900, 650):
            raise ValueError(f"Need exact 900×650 viewport, got {img.size}; no resizing permitted")
        return capture, img

    def settle():
        before = None
        for _ in range(10):
            payload, frame = screenshot()
            if before is not None and not ImageChops.difference(before, frame).getbbox():
                return payload, frame
            before = frame
            time.sleep(.35)
        raise RuntimeError("Viewport did not settle; ensure no system overlays or pointer visualization")

    adb("shell", "am", "start", "-W", "-S", "-n", component,
        "--ez", "winglass_pixel_fixture", "true", "--ez", "winglass_dark", str(args.dark).lower())
    time.sleep(1.1)
    closed_bytes, closed = settle()
    # The color grid spans the whole fixture to catch bars, inset origins and stale launch UI.
    c = closed.getpixel((180, 80))
    expected = (121, 190, 181) if not args.dark else (87, 134, 134)
    if max(abs(a-b) for a,b in zip(c,expected)) > 8:
        raise RuntimeError(f"Fixture grid absent at (180,80), color {c}; check fullscreen debug launch")
    adb("shell", "input", "tap", "450", "165")
    time.sleep(1.4)
    opened_bytes, opened = settle()
    difference = ImageChops.difference(closed, opened).crop((280, 196, 620, 330))
    largest = ImageChops.lighter(ImageChops.lighter(*difference.split()[:2]), difference.split()[2])
    changed = sum(largest.histogram()[4:])
    if changed < 6000:
        raise RuntimeError(f"Capture has no substantial open-menu body change: {changed} pixels")
    args.output.mkdir(parents=True, exist_ok=True)
    for state, png in [("open", opened_bytes), ("closed", closed_bytes)]:
        name = paths[state]
        meta = {
            "schema": 1, "platform": "android", "scene": "menu", "state": state, "theme": theme,
            "width": 900, "height": 650, "colorEncoding": "sdr-png",
            "captureSource": "adb-fixture-crop", "scale": 1.0,
            "viewportCrop": [0,0,900,650],
        }
        with name.open("xb") as f:
            f.write(png)
        with name.with_suffix(".json").open("x", encoding="utf-8") as f:
            f.write(json.dumps(meta, indent=2)+"\n")
    print(f"Validated {changed} changed body pixels and saved both {theme} states to {args.output}")

if __name__ == "__main__":
    main()
