#!/usr/bin/env python3
"""Pinned Glasmio -> WinGlass static API/motion candidate inventory, not a parity test."""
import argparse
from collections import Counter, defaultdict
import json
from pathlib import Path
import re
import subprocess

PIN = "c0c1950b757e48cba9e44ec153e54452b48d37a3"
DECL = re.compile(r"^(?P<same_line>@Composable[ \t]+)?(?P<mods>(?:(?:public|private|internal|protected|actual|expect|inline|suspend|operator|infix|tailrec)\s+)*)fun\s+(?:<[^>\n]+>\s*)?(?:[\w.<>?]+\.)?(?P<name>\w+)\s*\(", re.M)
ANNO = re.compile(r"@Composable\b")
MOTION = re.compile(r"\b(Animatable|animateTo|animateDecay|animateContentSize|animateItem|animate[A-Z]\w*AsState|animate\w*Offset|spring|tween|keyframes|snapTo|lerp|[A-Z]\w*Easing|AnimatedContent|AnimatedVisibility|detectDragGestures|detectTapGestures|draggable|anchoredDraggable|pointerInput|awaitPointerEventScope|withFrameNanos|NestedScrollConnection|OverscrollEffect)\b")
PLATFORM = re.compile(r"(?m)^import (?:android\.|androidx\.activity\.|androidx\.compose\.ui\.platform\.LocalView\b)")

def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args], text=True)

def sources_upstream(root, rev):
    paths = git(root, "ls-tree", "-r", "--name-only", rev).splitlines()
    for path in paths:
        if path.startswith("glasmio-") and "/src/main/" in path and path.endswith(".kt"):
            yield path, git(root, "show", f"{rev}:{path}")

def sources_desktop(root):
    for path in sorted(root.glob("winglass/src/main/**/*.kt")):
        yield path.relative_to(root).as_posix(), path.read_text(encoding="utf-8")

def scan(sources):
    components, animated = [], []
    for path, source in sources:
        path_motion = sorted(set(MOTION.findall(source)))
        if path_motion:
            animated.append(dict(path=path, signals=path_motion, android_import=bool(PLATFORM.search(source))))
        for m in DECL.finditer(source):
            if any(token in m["mods"].split() for token in ("private", "internal", "protected")):
                continue
            # Only top-level annotation lines; may include multi-line annotation calls.
            prefix = source[:m.start()].splitlines()[-16:]
            boundary = max((i for i, l in enumerate(prefix) if l and not l[0].isspace() and not l.startswith(("@", ")", "]"))), default=-1)
            if m["same_line"] or any(l.startswith("@") and ANNO.search(l) for l in prefix[boundary + 1:]):
                components.append(dict(name=m["name"], path=path, line=source.count("\n", 0, m.start()) + 1))
    return components, animated

def main():
    root = Path(__file__).resolve().parents[1]
    p = argparse.ArgumentParser(description=__doc__); p.add_argument("--glasmio", type=Path, default=root.parent / "Glasmio"); p.add_argument("--winglass", type=Path, default=root); p.add_argument("--rev", default=PIN); p.add_argument("--format", choices=("json", "text"), default="text")
    args = p.parse_args()
    up, upmotions = scan(sources_upstream(args.glasmio, args.rev))
    down, downmotions = scan(sources_desktop(args.winglass))
    matches = defaultdict(list)
    for item in down: matches[item["name"]].append(item)
    rows = [dict(**item, same_name=matches[item["name"]]) for item in up]
    if args.format == "json":
        print(json.dumps(dict(revision=git(args.glasmio, "rev-parse", args.rev).strip(), declarations=rows, upstream_motion=upmotions, desktop_motion=downmotions), indent=2)); return
    for module, count in sorted(Counter(x["path"].split("/")[0] for x in rows).items()):
        print(f"{module}: {count} source declarations")
    for row in rows:
        print(f'{row["name"]:<37} {"same name: " + str(len(row["same_name"])) if row["same_name"] else "no same name":<15} {Path(row["path"]).name}:{row["line"]}')
    print(f"Motion signal files: upstream {len(upmotions)}; desktop {len(downmotions)}; see --format json")

if __name__ == "__main__":
    main()
