"""M74 assets: the water features of a garden pond (water spout, waterfall stone, garden fountain) and their water sheets.

Pixel-art block textures from small seeded noise and a few fixed palettes: weathered grey-green stone with moss (spout), slate
layers (waterfall stone), light limestone with a carved band (fountain), bronze / verdigris pipe ends. Plus the two translucent
entity textures of the renderer: the scrolling falling-water sheet (16 x 64, tiles vertically) and the foam blobs (16 x 16,
tiles). Deterministic and procedural, no vanilla pixels.

Run from the repo root:  py tools/assetgen/water_features.py
"""
from __future__ import annotations

import math

import numpy as np

from common import BLOCK_TEX, TEX, save_png
from plumbing import _img, _rgb

POND_TEX = TEX / "entity" / "pond"


def _pick(palette, v):
    """Pixel art: map a 0..1 value to one of a few palette colours (no gradients)."""
    i = min(len(palette) - 1, max(0, int(v * len(palette))))
    return _rgb(palette[i])


def _noise(seed):
    return np.random.default_rng(seed).random((16, 16))


STONE = ["#5d625e", "#6b716b", "#79807a", "#878e86"]
MOSS = ["#3f5a35", "#4e6e3f", "#5f8049"]


def _mossy(seed, moss_bias):
    """Weathered grey-green stone; moss gathers where ``moss_bias(x, y)`` is high."""
    n, m = _noise(seed), _noise(seed + 1)

    def px(x, y):
        if m[y, x] * 0.7 + moss_bias(x, y) * 0.5 > 0.78:
            return _pick(MOSS, n[y, x])
        return _pick(STONE, n[y, x])
    return px


def spout_side():
    base = _mossy(7401, lambda x, y: y / 15.0)
    mortar = _rgb("#4b504c")

    def px(x, y):
        if y in (5, 10) or x == (4 if y < 5 else 11 if y < 10 else 7):  # blocky carved joints
            return mortar
        return base(x, y)
    return _img(px)


def spout_front():
    """The head's face: two carved eyes, a mouth ring (stone lips) and a darker nozzle ring in the middle."""
    base = _mossy(7402, lambda x, y: (15 - y) / 30.0)
    dark, deep, lip = _rgb("#3a3e3b"), _rgb("#2a2d2b"), _rgb("#8f968e")

    def px(x, y):
        d = math.hypot(x - 7.5, y - 8.5)
        if d < 1.9:
            return deep
        if d < 3.1:
            return dark
        if d < 4.2:
            return lip
        if y in (3, 4) and (3 <= x <= 5 or 10 <= x <= 12):
            return deep if y == 4 else dark  # eyes
        if y == 2 and (3 <= x <= 5 or 10 <= x <= 12):
            return lip  # brows
        return base(x, y)
    return _img(px)


def _bronze(seed, hole_r):
    n = _noise(seed)
    metal = ["#6b4a22", "#8a6130", "#a87a3c", "#c19450"]
    patina = ["#3f7a62", "#4f927a"]

    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d < hole_r:
            return _rgb("#15110c")
        if d < hole_r + 1.2:
            return _rgb("#4a3216")
        if n[y, x] > 0.86 and d > 5:
            return _rgb(patina[int(n[y, x] * 100) % 2])
        return _pick(metal, n[y, x] * 0.7 + 0.3 * (1 - d / 11))
    return _img(px)


SLATE = ["#4b5057", "#585e66", "#656c74", "#737a82"]


def fall_top():
    """Stone with a smooth, slightly darker worn channel down the middle (the water leaves at the front)."""
    n = _noise(7405)

    def px(x, y):
        c = _pick(SLATE, n[y, x])
        if 3 <= x <= 12:
            return c * (0.8 if abs(x - 7.5) < 3.5 else 0.88)
        if x in (0, 15) or y == 0:
            return c * 1.12
        return c
    return _img(px)


def fall_side():
    """Layered natural stone: horizontal slate strata of different shade, thin dark joints, a few cracks."""
    n = _noise(7406)
    rows = [0, 4, 7, 12]
    shade = [0.95, 1.1, 0.88, 1.03]

    def px(x, y):
        k = max(i for i, r in enumerate(rows) if y >= r)
        if y in rows and y:
            return _rgb("#34383d")
        c = _pick(SLATE, n[y, x] * 0.8 + 0.1) * shade[k]
        if (x * 5 + k * 3) % 16 == 0:  # vertical crack
            c = c * 0.75
        return c
    return _img(px)


def fountain_side():
    """Light limestone basin: faint ashlar courses and a carved band (grooves, diamonds)."""
    n = _noise(7407)
    stone = ["#c9c1a8", "#d3ccb4", "#ddd6bf", "#e6e0cc"]

    def px(x, y):
        if y in (4, 11) and x % 8 != 3:
            return _rgb("#9c957f")
        if y in (6, 9):
            return _rgb("#8d8670")
        if 7 <= y <= 8:
            return _rgb("#a9a28a") if (x + y) % 4 in (0, 1) else _rgb("#e6e0cc")
        return _pick(stone, n[y, x])
    return _img(px)


def fountain_top():
    """A stone rim with a darker inner bowl."""
    n = _noise(7408)
    rim = ["#cdc6ae", "#d8d1ba", "#e3dcc6"]
    bowl = ["#7f7a69", "#8b8674", "#979281"]

    def px(x, y):
        edge = max(abs(x - 7.5), abs(y - 7.5))
        if edge < 4.0:
            return _pick(bowl, n[y, x])
        if edge < 5.0:
            return _rgb("#6a6657")
        return _pick(rim, n[y, x])
    return _img(px)


def waterfall_sheet():
    """16 x 64 RGBA: a translucent sheet of falling water, light vertical streaks and foam highlights. Every column is periodic
    in y (period 16, 32 or 64), highlights wrap, so the tile is seamless vertically."""
    r = np.random.default_rng(7409)
    out = np.zeros((64, 16, 4), np.uint8)
    base = np.array([150, 195, 235], np.float64)
    light = np.array([225, 242, 252], np.float64)
    for x in range(16):
        period = int(r.choice([16, 32, 64]))
        phase = int(r.integers(0, period))
        run = int(r.choice([4, 8]))  # streaks are runs of equal value along the fall
        col = np.repeat(r.random(period // run), run)
        dim = 0.92 if r.random() < 0.3 else 1.0
        for y in range(64):
            v = col[(y + phase) % period]
            t, a = (0.6, 175) if v > 0.62 else (0.0, 135 + int(v * 30))
            c = base * dim * (1 - t) + light * t
            out[y, x] = [*np.clip(c, 0, 255).astype(np.uint8), a]
    for _ in range(26):
        x, y = int(r.integers(0, 16)), int(r.integers(0, 64))
        for dy in range(int(r.integers(1, 4))):
            out[(y + dy) % 64, x] = [245, 250, 255, 205]
    return out


def foam():
    """16 x 16 RGBA: soft white foam blobs on transparent (tileable: distances wrap round the edges)."""
    r = np.random.default_rng(7410)
    blobs = [(r.uniform(0, 16), r.uniform(0, 16), r.uniform(1.2, 2.8)) for _ in range(11)]
    out = np.zeros((16, 16, 4), np.uint8)
    for y in range(16):
        for x in range(16):
            v = 0.0
            for bx, by, br in blobs:
                dx = min(abs(x - bx), 16 - abs(x - bx))
                dy = min(abs(y - by), 16 - abs(y - by))
                v = max(v, 1.0 - math.hypot(dx, dy) / br)
            if v > 0.0:
                a = 235 if v > 0.45 else (170 if v > 0.2 else 90)
                out[y, x] = [250, 253, 255, a] if v > 0.2 else [215, 235, 248, a]
    return out


def write_all():
    out = []
    blocks = {
        "water_spout_side": spout_side(), "water_spout_front": spout_front(), "water_spout_nozzle": _bronze(7403, 2.6),
        "waterfall_stone_top": fall_top(), "waterfall_stone_side": fall_side(),
        "garden_fountain_side": fountain_side(), "garden_fountain_top": fountain_top(),
        "garden_fountain_nozzle": _bronze(7404, 2.0),
    }
    for name, img in blocks.items():
        out.append(save_png(img, BLOCK_TEX / f"{name}.png"))
    out.append(save_png(waterfall_sheet(), POND_TEX / "waterfall_sheet.png"))
    out.append(save_png(foam(), POND_TEX / "foam.png"))
    return out


if __name__ == "__main__":
    for p in write_all():
        print(p)
