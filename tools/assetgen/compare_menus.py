"""M84 (F8): compares the window pictures of two runs of the M84 client smoke (``-Psmoketestm84 -Pm84tag=<tag>``).

  py -I tools/assetgen/compare_menus.py <run>/screenshots before after [--out builds/m84/menus] [--sheet]

For every ``bettacraft_m84_<a>_menu_*.png`` with a partner ``bettacraft_m84_<b>_menu_*.png`` it counts the pixels that differ
and their bounding box. Without Dark Mode Everywhere the windows of M84 must give the pixels of the windows before M84 (their
frames are textures now): every pair with a difference is listed (and, with ``--out``, saved as before | after | diff). With
``--sheet`` a contact sheet of the pairs (``<out>/sheet.png``) is written, e.g. after against dark to look at the dark windows.
Exit code 1 when a pair differs and ``--expect-same`` is given.
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

import numpy as np
from PIL import Image


def load(p: Path) -> np.ndarray:
    return np.asarray(Image.open(p).convert("RGB"), dtype=np.int16)


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("shots", type=Path)
    ap.add_argument("a")
    ap.add_argument("b")
    ap.add_argument("--out", type=Path)
    ap.add_argument("--sheet", action="store_true")
    ap.add_argument("--expect-same", action="store_true")
    ap.add_argument("--tolerance", type=int, default=0, help="per channel difference that still counts as the same")
    args = ap.parse_args()
    pa = f"bettacraft_m84_{args.a}_menu_"
    pairs = []
    for f in sorted(args.shots.glob(pa + "*.png")):
        name = f.name[len(pa):]
        g = args.shots / f"bettacraft_m84_{args.b}_menu_{name}"
        if g.exists():
            pairs.append((name[:-4], f, g))
        else:
            print(f"only in {args.a}: {name}")
    for g in sorted(args.shots.glob(f"bettacraft_m84_{args.b}_menu_*.png")):
        if not (args.shots / (pa + g.name[len(f"bettacraft_m84_{args.b}_menu_"):])).exists():
            print(f"only in {args.b}: {g.name}")
    if args.out:
        args.out.mkdir(parents=True, exist_ok=True)
    differ = 0
    rows = []
    for name, f, g in pairs:
        x, y = load(f), load(g)
        if x.shape != y.shape:
            print(f"SIZE   {name}: {x.shape} vs {y.shape}")
            differ += 1
            continue
        d = np.abs(x - y).max(axis=2) > args.tolerance
        n = int(d.sum())
        if n:
            ys, xs = np.nonzero(d)
            box = (int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max()))
            print(f"DIFF   {name}: {n} px in {box}")
            differ += 1
            if args.out:
                diff = np.zeros_like(x)
                diff[d] = (255, 0, 255)
                trip = np.concatenate([x, y, diff], axis=1).astype(np.uint8)
                Image.fromarray(trip).save(args.out / f"{name}.png")
        else:
            print(f"SAME   {name}")
        rows.append((name, x, y))
    print(f"{len(pairs)} pairs, {differ} differ")
    if args.sheet and args.out and rows:
        thumbs = []
        for name, x, y in rows:
            pair = np.concatenate([x, y], axis=1).astype(np.uint8)
            im = Image.fromarray(pair)
            im.thumbnail((960, 360))
            thumbs.append(im)
        w = max(t.width for t in thumbs)
        cols = 2
        hs = [t.height for t in thumbs]
        h = max(hs)
        sheet = Image.new("RGB", (w * cols, h * ((len(thumbs) + cols - 1) // cols)), (30, 30, 30))
        for i, t in enumerate(thumbs):
            sheet.paste(t, ((i % cols) * w, (i // cols) * h))
        sheet.save(args.out / "sheet.png")
        print("sheet", args.out / "sheet.png")
    return 1 if args.expect_same and differ else 0


if __name__ == "__main__":
    sys.exit(main())
