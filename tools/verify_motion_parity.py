#!/usr/bin/env python3
"""Compare timestamped, native-size SDR motion captures without retiming or frame selection."""
import argparse
import hashlib
import json
from pathlib import Path

from PIL import Image, ImageCms

from verify_parity import LOCAL_SOURCES, REQUIRED_SOURCES, read_sidecar, verify


def bounded_int(value, label, lower=0, upper=2**63-1):
    if type(value) is not int or not lower <= value <= upper:
        raise ValueError(f"{label}: expected integer in [{lower}, {upper}]")
    return value


def read_json(path):
    result = json.loads(path.read_text(encoding="utf-8"))
    if not isinstance(result, dict):
        raise ValueError(f"{path.name}: expected object")
    return result


def read_plan(path):
    data = read_json(path)
    points = data.get("checkpoints")
    if data.get("schema") != 1 or not isinstance(data.get("event"), str) or not data["event"]:
        raise ValueError("Expected schema 1 and a nonempty event label")
    if not isinstance(points, list) or not 3 <= len(points) <= 600:
        raise ValueError("Plan must specify between 3 and 600 checkpoints")
    offsets = []
    for point in points:
        if not isinstance(point, dict) or not isinstance(point.get("state"), str) or not point["state"]:
            raise ValueError("Each checkpoint needs an expected state label")
        if type(point.get("mustChange", False)) is not bool:
            raise ValueError("mustChange must be boolean")
        offsets.append(bounded_int(point.get("offsetUs"), "offsetUs", -10**9, 10**9))
    if offsets != sorted(set(offsets)) or not offsets[0] < 0 < offsets[-1] or sum(x > 0 for x in offsets) < 2:
        raise ValueError("Need ordered unique offsets, with pre-event and at least two post-event samples")
    if points[0].get("mustChange") or not any(p.get("mustChange") and p["offsetUs"] > 0 for p in points):
        raise ValueError("Require at least one changing checkpoint after the event")
    return data


def read_track(path, plan, platform, time_tolerance_us, allow_local):
    data = read_json(path)
    frames = data.get("frames")
    event_us = bounded_int(data.get("eventUs"), "eventUs")
    event_uncertainty = (bounded_int(data.get("eventInputRoundTripUs", 0), "eventInputRoundTripUs") + 1) // 2
    if data.get("schema") != 1 or data.get("event") != plan["event"] or not isinstance(frames, list):
        raise ValueError(f"{path.name}: wrong schema/event or missing frames")
    points = plan["checkpoints"]
    if len(frames) != len(points):
        raise ValueError(f"{path.name}: unexpected frame count ({len(frames)} vs {len(points)})")
    sources = REQUIRED_SOURCES | LOCAL_SOURCES if allow_local else REQUIRED_SOURCES
    root = path.resolve().parent
    prior_timestamp = -1
    seen = set()
    baseline = None
    result = []
    for frame, point in zip(frames, points, strict=True):
        if not isinstance(frame, dict) or not isinstance(frame.get("png"), str):
            raise ValueError(f"{path.name}: each frame needs an original PNG filename")
        png = root / frame["png"]
        if png.suffix != ".png" or png.parent != root or png.is_symlink() or png.with_suffix(".json").is_symlink() or png in seen:
            raise ValueError(f"{path.name}: use unique, local PNG/JSON pairs, no symlinks")
        seen.add(png)
        timestamp = bounded_int(frame.get("capturedUs"), "capturedUs")
        offset = timestamp - event_us
        if timestamp <= prior_timestamp or abs(offset - point["offsetUs"]) > time_tolerance_us:
            raise ValueError(f"{png.name}: invalid timing; offset {offset}us, expected {point['offsetUs']}us")
        before = bounded_int(frame.get("captureBeforeUs", timestamp), "captureBeforeUs")
        after = bounded_int(frame.get("captureAfterUs", timestamp), "captureAfterUs")
        if ("captureBeforeUs" in frame) != ("captureAfterUs" in frame) or not before <= timestamp <= after:
            raise ValueError(f"{png.name}: inconsistent capture bounds")
        earliest, latest = before - event_us - event_uncertainty, after - event_us + event_uncertainty
        if (point["offsetUs"] < 0 and latest >= 0) or (point["offsetUs"] >= 0 and earliest < 0):
            raise ValueError(f"{png.name}: capture crossed the event boundary")
        if max(abs(earliest - point["offsetUs"]), abs(latest - point["offsetUs"])) > time_tolerance_us:
            raise ValueError(f"{png.name}: capture interval exceeds checkpoint timing tolerance")
        prior_timestamp = timestamp
        meta = read_sidecar(png, sources)
        if (not allow_local and meta["platform"] != platform) or meta["state"] != point["state"]:
            raise ValueError(f"{png.name}: platform or checkpoint state mismatch")
        fixed = tuple(meta[k] for k in ("scene", "theme", "width", "height", "platform"))
        if baseline is None:
            baseline = fixed
        if fixed != baseline:
            raise ValueError(f"{png.name}: fixture fields changed during recording")
        with Image.open(png) as img:
            digest = hashlib.sha256(img.convert("RGB").tobytes()).digest()
        result.append((png, offset, digest, earliest, latest))
    return result


def verify_motion(plan_path, windows, android, *, time_tolerance_us=2500, tolerance=1, allow_local=False):
    bounded_int(time_tolerance_us, "time tolerance in microseconds", upper=100_000)
    bounded_int(tolerance, "channel tolerance", upper=255)
    plan = read_plan(plan_path)
    left = read_track(windows, plan, "windows", time_tolerance_us, allow_local)
    right = read_track(android, plan, "android", time_tolerance_us, allow_local)
    checks = []
    for idx, (point, (a, ta, da, min_a, max_a), (b, tb, db, min_b, max_b)) in enumerate(zip(plan["checkpoints"], left, right, strict=True)):
        skew = abs(ta - tb)
        maximum_skew = max(abs(min_a - max_b), abs(max_a - min_b))
        moved_left = idx > 0 and da != left[idx - 1][2]
        moved_right = idx > 0 and db != right[idx - 1][2]
        pixel = verify(a, b, tolerance=tolerance, allow_local=allow_local)
        checks.append({
            "state": point["state"], "expected_us": point["offsetUs"],
            "left_us": ta, "right_us": tb, "skew_us": skew, "max_possible_skew_us": maximum_skew,
            "timing_pass": maximum_skew <= time_tolerance_us,
            "change_required": point.get("mustChange", False),
            "left_changed": moved_left, "right_changed": moved_right,
            "motion_pass": not point.get("mustChange") or (moved_left and moved_right),
            "pixel_pass": pixel["pass"], "pixels": pixel["pixels"], "exact": pixel["exact"],
            "beyond_tolerance": pixel["beyond_tolerance"], "max_channel_delta_8bit": pixel["max_channel_delta_8bit"],
        })
    return {
        "mode": "local-motion-comparator-check" if allow_local else "windows-android-timed-pixel-check",
        "event": plan["event"],
        "not_evidence_of": ["native HDR output", "unsampled timing or states", "metadata provenance"],
        "pass": all(row["timing_pass"] and row["motion_pass"] and row["pixel_pass"] for row in checks),
        "checkpoints": checks,
    }


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    for name in ("plan", "windows", "android"):
        cli.add_argument(name, type=Path)
    cli.add_argument("--time-tolerance-us", type=int, default=2500)
    cli.add_argument("--tolerance", type=int, default=1)
    cli.add_argument("--allow-local", action="store_true")
    args = cli.parse_args()
    try:
        result = verify_motion(args.plan, args.windows, args.android,
                               time_tolerance_us=args.time_tolerance_us, tolerance=args.tolerance,
                               allow_local=args.allow_local)
    except (OSError, ValueError, TypeError, ImageCms.PyCMSError) as error:
        cli.error(str(error))
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0 if result["pass"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
