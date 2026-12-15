#!/usr/bin/env python3
"""Compare aligned SDR PNG fixtures without resizing. Requires Pillow."""
import argparse
import json
from pathlib import Path

from PIL import Image, ImageChops


def compare(left_path, right_path, roi=None, tolerance=1, heatmap=None):
    with Image.open(left_path) as source:
        left = source.convert("RGBA")
    with Image.open(right_path) as source:
        right = source.convert("RGBA")
    if left.size != right.size:
        raise ValueError(f"不同图像尺寸，不能逐像素对照：{left.size} / {right.size}")
    if roi is not None:
        x0, y0, x1, y1 = roi
        if not (0 <= x0 < x1 <= left.width and 0 <= y0 < y1 <= left.height):
            raise ValueError("ROI 不在图像范围内")
        left, right = left.crop(roi), right.crop(roi)
    if not 0 <= tolerance <= 255:
        raise ValueError("容差须在 0～255")
    channels = ImageChops.difference(left, right).split()
    max_delta = channels[0]
    for channel in channels[1:]:
        max_delta = ImageChops.lighter(max_delta, channel)
    hist = max_delta.histogram()
    count = left.width * left.height
    if heatmap:
        max_delta.point([min(i * 6, 255) for i in range(256)]).save(heatmap)
    return {
        "size": left.size,
        "pixels": count,
        "exact": hist[0],
        "beyond_tolerance": sum(hist[tolerance + 1:]),
        "tolerance": tolerance,
        "max_channel_delta_8bit": max(i for i, n in enumerate(hist) if n),
        "mean_absolute_channel_delta_8bit": round(
            sum(sum(i * n for i, n in enumerate(ch.histogram())) for ch in channels) / (4 * count), 5
        ),
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("reference", type=Path)
    parser.add_argument("candidate", type=Path)
    parser.add_argument("--roi", type=int, nargs=4, metavar=("X0", "Y0", "X1", "Y1"))
    parser.add_argument("--tolerance", type=int, default=1)
    parser.add_argument("--heatmap", type=Path)
    args = parser.parse_args()
    try:
        result = compare(args.reference, args.candidate, args.roi, args.tolerance, args.heatmap)
    except (ValueError, OSError) as error:
        parser.error(str(error))
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return int(result["beyond_tolerance"] > 0)


if __name__ == "__main__":
    raise SystemExit(main())
