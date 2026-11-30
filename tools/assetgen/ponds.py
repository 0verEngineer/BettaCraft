"""M71 assets (part A): the pond pump.

A squat garden pond pump: a moss green housing with a darker frame, brushed steel bands; the front has a round intake grille
(dark slots, a steel ring; the active front shows water blue behind the grille), the top a steel cap with a pipe socket in the
middle, the sides vertical cooling ribs, the bottom plain steel. Deterministic and procedural, no vanilla pixels.

M72: the pond heater and the pond cooler (segment blocks of the multiblock filter): brushed steel like the filter chambers with a
large window on every side behind which the thick orange heating coil glows (the cooler: ice-blue fins round a dark core), a moss
green foot band and a lamp; the top and bottom a steel cap with vents round the lamp (orange or blue).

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


def segment_side(cooling):
    """M72: the side of a pond heater (``cooling`` False) or cooler segment of the multiblock filter: brushed steel like the
    filter chambers with a large window (the dark frame of the chambers) behind which the thick orange heating coil glows (the
    cooler: ice-blue fins round a dark core), a moss green foot band and a small lamp in the corner."""
    img = steel(7201 if not cooling else 7202, "#b7bec6")
    lamp = _rgb("#4fb3ff") if cooling else _rgb("#ff7a1f")
    for y in range(2, 12):
        for x in range(3, 13):
            if x in (3, 12) or y in (2, 11):
                c = _rgb("#464c54")  # the window frame
            elif cooling:
                c = _rgb("#1f3e5c") if 7 <= x <= 8 else (_rgb("#9fd8f5") if y % 2 == 0 else _rgb("#d6eef5"))
            else:
                coil = (y % 3) != 1
                c = _rgb("#f08a2a") * (1.0 - 0.15 * (x in (4, 11))) if coil and 4 <= x <= 11 else _rgb("#5a2a12")
            img[y, x, :3] = np.clip(c, 0, 255).astype(np.uint8)
    for y in (13, 14):  # the foot band
        for x in range(1, 15):
            img[y, x, :3] = np.clip(_rgb(GREEN) * (0.9 + 0.06 * ((x + y) % 2)), 0, 255).astype(np.uint8)
    img[1:3, 13:15, :3] = lamp.astype(np.uint8)
    return img


def segment_top(cooling):
    """M72: the top and bottom of a pond heater or cooler segment: a steel cap with two rows of vents and the round lamp."""
    cap = steel(7203 if not cooling else 7204, "#aeb6bf")
    lamp = _rgb("#4fb3ff") if cooling else _rgb("#ff7a1f")

    def px(x, y):
        d = math.hypot(x - 7.5, y - 7.5)
        if d < 2.0:
            return lamp
        if d < 3.0:
            return _rgb("#2a2f34")
        if y in (3, 12) and 3 <= x <= 12 and x % 2 == 1:
            return _rgb("#0c0e10")
        return cap[y, x, :3].astype(np.float64)
    return _img(px)


def write_all():
    out = []
    for cooling, name in ((False, "pond_heater"), (True, "pond_cooler")):  # M72: the segments of the multiblock filter
        out.append(save_png(segment_side(cooling), BLOCK_TEX / f"{name}_side.png"))
        out.append(save_png(segment_top(cooling), BLOCK_TEX / f"{name}_top.png"))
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
