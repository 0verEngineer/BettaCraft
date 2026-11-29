"""M71 assets (part A): the pond pump.

A squat garden pond pump: a moss green housing with a darker frame, brushed steel bands; the front has a round intake grille
(dark slots, a steel ring; the active front shows water blue behind the grille), the top a steel cap with a pipe socket in the
middle, the sides vertical cooling ribs, the bottom plain steel. Deterministic and procedural, no vanilla pixels.

Run from the repo root:  py tools/assetgen/ponds.py
"""
from __future__ import annotations

import math

import numpy as np

from common import BLOCK_TEX, save_png
from plumbing import _img, _rgb, steel

GREEN = "#3f6b45"
GREEN_DARK = "#2a4a30"
STEEL = "#aeb6bf"


def _housing(seed):
    r = np.random.default_rng(seed)
    noise = r.random((16, 16)) * 0.08

    def base(x, y):
        c = _rgb(GREEN) * (0.92 + noise[y, x])
        if x in (0, 15) or y in (0, 15):
            return _rgb(GREEN_DARK)
        if y in (2, 13):  # the steel bands
            return _rgb(STEEL) * (0.9 + noise[y, x])
        return c
    return base


def front(active):
    """The intake: a round grille in a steel ring; behind it dark, or water blue while the pump runs a pond."""
    base = _housing(7101)
    behind = _rgb("#2f78c4") if active else _rgb("#14181c")

    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d < 3.6:
            return _rgb("#20262c") if (x % 2 == 0) else behind * (0.9 + 0.1 * ((y * 7) % 3))
        if d < 4.6:
            return _rgb(STEEL) * (1.0 - 0.08 * (y > 7.5))
        return base(x, y)
    return _img(px)


def side():
    """Vertical cooling ribs between the steel bands."""
    base = _housing(7102)

    def px(x, y):
        if 4 <= y <= 11 and 2 <= x <= 13 and x % 3 == 1:
            return _rgb(GREEN_DARK) * 0.9
        return base(x, y)
    return _img(px)


def top():
    """A steel cap with a dark pipe socket in the middle."""
    cap = steel(7103, STEEL)

    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d < 2.2:
            return _rgb("#121518")
        if d < 3.4:
            return _rgb("#7b8794")
        if x in (0, 15) or y in (0, 15):
            return _rgb(GREEN_DARK)
        return cap[y, x, :3].astype(np.float64)
    return _img(px)


def write_all():
    out = []
    blocks = {
        "pond_pump_front": front(False), "pond_pump_front_active": front(True), "pond_pump_side": side(),
        "pond_pump_top": top(), "pond_pump_bottom": steel(7104, "#9aa4ae"),
    }
    for name, img in blocks.items():
        out.append(save_png(img, BLOCK_TEX / f"{name}.png"))
    return out


if __name__ == "__main__":
    for p in write_all():
        print(p)
