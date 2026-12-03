"""M74 assets: the water features of a garden pond (water spout, waterfall stone, garden fountain) and their water sheets.

Pixel-art block textures from small seeded noise and a few fixed palettes: weathered grey-green stone with moss (spout), slate
layers (waterfall stone), light limestone with a carved band (fountain), bronze / verdigris pipe ends. Plus the two translucent
entity textures of the renderer (grey, tinted with the biome's water colour like vanilla water): the falling sheet with soft
edges, the flowing surface of a waterfall stone's channel, the band of a ripple ring and the churned foam. Deterministic and
procedural, no vanilla pixels.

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


def _wrap_blur(a, k=1):
    """Box blur with wrap-around (keeps the tiles seamless)."""
    out = np.zeros_like(a)
    n = 0
    for dy in range(-k, k + 1):
        for dx in range(-k, k + 1):
            out += np.roll(np.roll(a, dy, 0), dx, 1)
            n += 1
    return out / n


def _grey_rgba(v, alpha):
    """Grey (tinted with the biome's water colour by the renderer, like vanilla water) + alpha."""
    g = np.clip(v * 255, 0, 255).astype(np.uint8)
    a = np.clip(alpha, 0, 255).astype(np.uint8)
    return np.dstack([g, g, g, a])


def water_sheet():
    """32 x 64 RGBA, grey (tinted with the water colour): a falling sheet of water. Vertical streaks of different lengths and
    speeds (each column periodic in 64, so the tile is seamless vertically), a few bright glints; the alpha fades out over the
    four outer columns on each side, so the sheet has soft edges."""
    r = np.random.default_rng(7409)
    v = np.zeros((64, 32))
    for x in range(32):
        period = int(r.choice([16, 32, 64]))
        col = np.interp(np.arange(64) % period, np.linspace(0, period, 6), r.uniform(0.70, 0.95, 6))
        v[:, x] = np.roll(col, int(r.integers(0, 64)))
    v = _wrap_blur(v, 1) * 0.6 + v * 0.4
    for _ in range(18):  # bright glints, short vertical dashes
        x, y = int(r.integers(2, 30)), int(r.integers(0, 64))
        for dy in range(int(r.integers(2, 6))):
            v[(y + dy) % 64, x] = 1.0
    alpha = 150 + (v - 0.7) * 260
    edge = np.minimum(np.arange(32), 31 - np.arange(32)).astype(np.float64)
    alpha = alpha * np.clip((edge + 0.5) / 4.5, 0, 1)[None, :]
    return _grey_rgba(v, alpha)


def water_surface():
    """32 x 32 RGBA, grey (tinted): the flowing water in a waterfall stone's channel, soft ripple bands across the flow (rows),
    seamless both ways; scrolled towards the lip by the renderer."""
    r = np.random.default_rng(7411)
    yy, xx = np.mgrid[0:32, 0:32]
    v = 0.78 + 0.08 * np.sin(2 * np.pi * (yy / 32 * 3 + 0.15 * np.sin(2 * np.pi * xx / 32 * 2)))
    v += 0.06 * _wrap_blur(r.random((32, 32)), 2)
    for _ in range(10):
        x, y = int(r.integers(0, 32)), int(r.integers(0, 32))
        for dx in range(int(r.integers(2, 5))):
            v[y, (x + dx) % 32] = 1.0
    return _grey_rgba(np.clip(v, 0, 1), 175 + (v - 0.78) * 200)


def ripple():
    """32 x 8 RGBA: the band of a ripple ring (u round the ring, v across it): white, its alpha a soft hump across the band with
    a little unevenness along it."""
    r = np.random.default_rng(7412)
    out = np.zeros((8, 32, 4), np.uint8)
    along = 0.8 + 0.2 * _wrap_blur(r.random((1, 32)), 0)[0]
    for y in range(8):
        hump = math.exp(-((y - 3.5) / 1.6) ** 2)
        for x in range(32):
            out[y, x] = [245, 250, 255, int(230 * hump * along[x])]
    return out


def foam_band():
    """32 x 16 RGBA: churned foam where falling water hits the pond: clusters of white bubbles of different sizes over a thin
    milky veil, seamless both ways (its offset jumps a little every frame in the renderer, so the foam boils)."""
    r = np.random.default_rng(7410)
    v = np.zeros((16, 32))
    for _ in range(46):
        bx, by, br = r.uniform(0, 32), r.uniform(0, 16), r.uniform(0.8, 2.6)
        for y in range(16):
            for x in range(32):
                dx = min(abs(x - bx), 32 - abs(x - bx))
                dy = min(abs(y - by), 16 - abs(y - by))
                v[y, x] = max(v[y, x], 1.0 - math.hypot(dx, dy) / br)
    v = np.clip(v, 0, 1)
    alpha = np.where(v > 0.5, 235, np.where(v > 0.15, 150 + v * 120, 55))
    out = _grey_rgba(0.85 + 0.15 * v, alpha)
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
    out.append(save_png(water_sheet(), POND_TEX / "water_sheet.png"))
    out.append(save_png(water_surface(), POND_TEX / "water_surface.png"))
    out.append(save_png(ripple(), POND_TEX / "ripple.png"))
    out.append(save_png(foam_band(), POND_TEX / "foam_band.png"))
    return out


if __name__ == "__main__":
    for p in write_all():
        print(p)
