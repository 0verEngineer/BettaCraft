"""M84 (F2) / M84.1 (F1): the food bench (``block/food_bench_top_<sides>_<corners>``, ``block/food_bench_board``, ``block/food_bench_side``).

The top: a light work board of three planks with a pale green rubber mat where the jars stand. M84.1: benches side by side join into
one table, so the mat runs through as one mat over the whole table: one top texture per way a bench block can have neighbours (its
four sides and, where both sides of a corner are benches, whether the bench diagonally there is one too: 47 textures). The mat of a
block and its rim are worked out on the 3 x 3 blocks around it, so the textures of neighbours always meet. The board: the top
without the mat (its underside). The side: darker oak with a vertical grain (legs, apron, shelf); the datagen (``DataGenM84``) cuts
the faces out of these textures where the boxes are, so the grain runs through a table of several benches. Procedural and
deterministic.

Run alone:  py tools/assetgen/food_bench.py
"""
from __future__ import annotations

import numpy as np

from common import BLOCK_TEX, save_png

N = 16
SIDES = "nesw"
CORNERS = ("ne", "se", "sw", "nw")


def _rgb(h: str) -> np.ndarray:
    h = h.lstrip("#")
    return np.array([int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)], np.float64)


def _out(rgb: np.ndarray) -> np.ndarray:
    img = np.zeros((N, N, 4), np.uint8)
    img[..., :3] = np.clip(np.rint(rgb), 0, 255).astype(np.uint8)
    img[..., 3] = 255
    return img


def board() -> np.ndarray:
    """The light work board: three planks along x with dark seams, a slight grain per row."""
    rng = np.random.default_rng(8401)
    rgb = np.tile(_rgb("#b48a58"), (N, N, 1))
    for y in range(N):
        rgb[y] += (rng.normal(0, 4) + np.sin(np.arange(N) * 0.7 + y) * 3)[:, None]
    for y in (0, 5, 10):
        rgb[y] = _rgb("#7a5a36")
    return rgb


def variants():
    """Every top variant: (name, sides dict, corners dict); a corner only where both of its sides are benches."""
    out = []
    for m in range(16):
        s = {SIDES[i]: bool(m >> i & 1) for i in range(4)}
        open_corners = [c for c in CORNERS if s[c[0]] and s[c[1]]]
        for cm in range(1 << len(open_corners)):
            c = {k: False for k in CORNERS}
            for j, k in enumerate(open_corners):
                c[k] = bool(cm >> j & 1)
            name = "".join("1" if s[k] else "0" for k in SIDES) + "_" + "".join("1" if c[k] else "0" for k in CORNERS)
            out.append((name, s, c))
    return out


def mat_mask(s: dict, c: dict) -> np.ndarray:
    """The mat on the 3 x 3 blocks around the bench (48 x 48 px; True = mat)."""
    present = np.zeros((3, 3), bool)  # [row (z), col (x)]
    present[1, 1] = True
    present[0, 1], present[1, 2], present[2, 1], present[1, 0] = s["n"], s["e"], s["s"], s["w"]
    present[0, 2], present[2, 2], present[2, 0], present[0, 0] = c["ne"], c["se"], c["sw"], c["nw"]
    m = np.zeros((48, 48), bool)
    for bz in range(3):
        for bx in range(3):
            if not present[bz, bx]:
                continue
            x0, z0 = bx * N, bz * N
            m[z0 + 3:z0 + 13, x0 + 3:x0 + 13] = True
            if bx < 2 and present[bz, bx + 1]:
                m[z0 + 3:z0 + 13, x0 + 13:x0 + 19] = True
            if bz < 2 and present[bz + 1, bx]:
                m[z0 + 13:z0 + 19, x0 + 3:x0 + 13] = True
            if bx < 2 and bz < 2 and present[bz, bx + 1] and present[bz + 1, bx] and present[bz + 1, bx + 1]:
                m[z0 + 13:z0 + 19, x0 + 13:x0 + 19] = True
    return m


def top(s: dict, c: dict) -> np.ndarray:
    rng = np.random.default_rng(8403)
    rgb = board()
    m = mat_mask(s, c)
    mat, rim = _rgb("#6f9a6a"), _rgb("#8cb486")
    noise = rng.normal(0, 3, (N, N))
    for y in range(N):
        for x in range(N):
            gy, gx = y + N, x + N
            if not m[gy, gx]:
                continue
            edge = not m[gy - 1:gy + 2, gx - 1:gx + 2].all()
            rgb[y, x] = rim if edge else mat + noise[y, x]
    # a few scratches in the middle of the mat (always mat)
    for x, y in ((5, 6), (9, 9), (7, 4)):
        rgb[y, x] = rgb[y, x + 1] = mat * 0.82
    return _out(rgb)


def side() -> np.ndarray:
    rng = np.random.default_rng(8402)
    rgb = np.tile(_rgb("#6e4a2a"), (N, N, 1))
    for x in range(N):
        rgb[:, x] += rng.normal(0, 5) + (6 if x % 4 == 1 else 0)
    for y in range(N):
        rgb[y] += rng.normal(0, 2, N)[:, None]
    return _out(rgb)


def write_all() -> list:
    old = BLOCK_TEX / "food_bench_top.png"
    if old.exists():
        old.unlink()
    out = [save_png(_out(board()), BLOCK_TEX / "food_bench_board.png"), save_png(side(), BLOCK_TEX / "food_bench_side.png")]
    for name, s, c in variants():
        out.append(save_png(top(s, c), BLOCK_TEX / f"food_bench_top_{name}.png"))
    return out


if __name__ == "__main__":
    ps = write_all()
    print("wrote", len(ps), "textures")
