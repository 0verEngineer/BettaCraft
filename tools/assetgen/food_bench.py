"""M84 (F2): the food bench (``block/food_bench_top``, ``block/food_bench_side``).

The top: a light work board of three planks with a pale green rubber mat in the middle (where the jars stand) and a few scratches;
the side: darker oak with a vertical grain (legs, apron, shelf). The datagen (``DataGenM84``) cuts the faces out of these textures where
the boxes are, so the grain runs through a table of several benches. Procedural and deterministic.

Run alone:  py tools/assetgen/food_bench.py
"""
from __future__ import annotations

import numpy as np

from common import BLOCK_TEX, save_png

N = 16


def _rgb(h: str) -> np.ndarray:
    h = h.lstrip("#")
    return np.array([int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)], np.float64)


def _out(rgb: np.ndarray) -> np.ndarray:
    img = np.zeros((N, N, 4), np.uint8)
    img[..., :3] = np.clip(np.rint(rgb), 0, 255).astype(np.uint8)
    img[..., 3] = 255
    return img


def top() -> np.ndarray:
    rng = np.random.default_rng(8401)
    rgb = np.tile(_rgb("#b48a58"), (N, N, 1))
    # three planks along x with dark seams, a slight grain per row
    for y in range(N):
        rgb[y] += (rng.normal(0, 4) + np.sin(np.arange(N) * 0.7 + y) * 3)[:, None]
    for y in (0, 5, 10, 15):
        rgb[y] = _rgb("#7a5a36")
    # the green mat in the middle (where jars and tubs stand), with a lighter rim
    mat = _rgb("#6f9a6a")
    for y in range(3, 13):
        for x in range(3, 13):
            rgb[y, x] = mat + rng.normal(0, 3)
    rgb[3, 3:13] = rgb[12, 3:13] = _rgb("#8cb486")
    rgb[3:13, 3] = rgb[3:13, 12] = _rgb("#8cb486")
    # scratches
    for _ in range(3):
        x, y = rng.integers(4, 11), rng.integers(4, 11)
        rgb[y, x] = rgb[y, x + 1] = mat * 0.82
    return _out(rgb)


def side() -> np.ndarray:
    rng = np.random.default_rng(8402)
    rgb = np.tile(_rgb("#6e4a2a"), (N, N, 1))
    for x in range(N):
        rgb[:, x] += rng.normal(0, 5) + (6 if x % 4 == 1 else 0)
    for y in range(N):
        rgb[y] += rng.normal(0, 2, N)[:, None]
    rgb[:, 0] *= 0.85
    rgb[:, 15] *= 0.85
    return _out(rgb)


def write_all() -> list:
    return [save_png(top(), BLOCK_TEX / "food_bench_top.png"), save_png(side(), BLOCK_TEX / "food_bench_side.png")]


if __name__ == "__main__":
    for p in write_all():
        print("wrote", p)
