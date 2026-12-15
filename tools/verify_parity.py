#!/usr/bin/env python3
"""Gate physical-pixel WinGlass/Glasmio comparisons; never resize or infer provenance."""
import argparse
import io
import json
from pathlib import Path

from PIL import Image, ImageCms

from compare_pixels import compare


TEXT_KEYS = ("scene", "state", "theme")
REQUIRED_SOURCES = {"windows": "visible-client-window", "android": "adb-fixture-crop"}
LOCAL_SOURCES = {"linux": "visible-client-window", "desktop": "visible-client-window"}


def read_sidecar(png, sources):
    sidecar = png.with_suffix(".json")
    meta = json.loads(sidecar.read_text(encoding="utf-8"))
    if meta.get("schema") != 1 or meta.get("colorEncoding") != "sdr-png" or meta.get("scale") != 1.0:
        raise ValueError(f"{sidecar.name}: require schema 1, SDR PNG and native 1× pixels")
    platform = meta.get("platform")
    if platform not in sources or meta.get("captureSource") != sources[platform]:
        raise ValueError(f"{sidecar.name}: unsupported platform or capture source")
    if any(not isinstance(meta.get(k), str) or not meta[k] for k in TEXT_KEYS):
        raise ValueError(f"{sidecar.name}: missing scene, state, or theme")
    with Image.open(png) as image:
        if image.format != "PNG" or image.mode not in ("RGB", "RGBA"):
            raise ValueError(f"{png.name}: need an original 8-bit RGB/RGBA PNG, not a converted image")
        if (meta.get("width"), meta.get("height")) != image.size:
            raise ValueError(f"{png.name}: pixel size does not match its sidecar")
        if "icc_profile" in image.info:
            profile = ImageCms.ImageCmsProfile(io.BytesIO(image.info["icc_profile"]))
            if "srgb" not in ImageCms.getProfileName(profile).lower():
                raise ValueError(f"{png.name}: the embedded profile is not sRGB")
        if image.mode == "RGBA" and image.getchannel("A").getextrema() != (255, 255):
            raise ValueError(f"{png.name}: screenshot unexpectedly contains transparent pixels")
    return meta


def verify(windows, android, tolerance=1, max_bad_pixels=0, roi=None, heatmap=None, allow_local=False):
    if max_bad_pixels < 0:
        raise ValueError("max_bad_pixels must not be negative")
    sources = REQUIRED_SOURCES | LOCAL_SOURCES if allow_local else REQUIRED_SOURCES
    left, right = (read_sidecar(p, sources) for p in (windows, android))
    if not allow_local and (left["platform"], right["platform"]) != ("windows", "android"):
        raise ValueError("Device acceptance needs a Windows capture followed by an Android capture")
    for name in (*TEXT_KEYS, "width", "height"):
        if left[name] != right[name]:
            raise ValueError(f"Fixture mismatch: {name}: {left[name]} != {right[name]}")
    data = compare(windows, android, roi, tolerance, heatmap)
    if max_bad_pixels > data["pixels"]:
        raise ValueError("max_bad_pixels exceeds compared area")
    return {
        "mode": "local-comparator-check" if allow_local else "windows-android-pixel-check",
        "scope": "requested ROI" if roi else "physical fixture viewport",
        "not_evidence_of": ["native HDR output", "identical animation timing", "unverified sidecar provenance"],
        "left_platform": left["platform"],
        "right_platform": right["platform"],
        "scene": left["scene"],
        "state": left["state"],
        "theme": left["theme"],
        "max_bad_pixels": max_bad_pixels,
        "pass": data["beyond_tolerance"] <= max_bad_pixels,
        **data,
    }


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("windows", type=Path)
    cli.add_argument("android", type=Path)
    cli.add_argument("--tolerance", type=int, default=1)
    cli.add_argument("--max-bad-pixels", type=int, default=0)
    cli.add_argument("--roi", type=int, nargs=4, metavar=("X0", "Y0", "X1", "Y1"))
    cli.add_argument("--heatmap", type=Path)
    cli.add_argument("--allow-local", action="store_true", help="Test comparator on non-device inputs; never counts as device acceptance")
    args = cli.parse_args()
    try:
        result = verify(args.windows, args.android, args.tolerance, args.max_bad_pixels,
                        args.roi, args.heatmap, args.allow_local)
    except (OSError, ValueError, TypeError, ImageCms.PyCMSError) as error:
        cli.error(str(error))
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0 if result["pass"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
