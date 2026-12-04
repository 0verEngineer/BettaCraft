"""M75 assets: the substrate trowel (issue #1).

The item icon: a leaf-shaped steel blade pointing to the top right with a raised middle ridge, a brass ferrule and a turned
wooden handle to the bottom left, a few grains of sand and gravel on the blade. Pixel art from fixed palettes, no gradients
other than the two-tone bevel of the blade; deterministic. The menu's panel is in ``gui.py`` (``trowel.png``).

Run from the repo root:  py tools/assetgen/trowel.py
"""
from __future__ import annotations

import numpy as np

from common import ITEM_TEX, save_png

STEEL_LIGHT = (222, 228, 232, 255)
STEEL = (178, 186, 194, 255)
STEEL_DARK = (118, 126, 136, 255)
STEEL_EDGE = (78, 84, 94, 255)
RIDGE = (246, 248, 250, 255)
BRASS = (196, 156, 62, 255)
BRASS_DARK = (132, 98, 34, 255)
WOOD = (132, 88, 50, 255)
WOOD_LIGHT = (164, 116, 68, 255)
WOOD_DARK = (84, 54, 30, 255)
SAND = (219, 205, 152, 255)
GRAVEL = (128, 122, 118, 255)


def _blade_half_width(along: float) -> float:
    """Half the width of the blade (across the diagonal) at a point along it: widest a third of the way, a sharp tip."""
    if along < 1 or along > 13:
        return -1.0
    if along <= 4:
        return 2.0 + (along - 1) * 0.9  # from the ferrule out to the widest part
    return 4.7 * (13.4 - along) / 9.4  # straight edges down to the tip


def trowel_icon() -> np.ndarray:
    img = np.zeros((16, 16, 4), np.uint8)
    # the blade along the diagonal from (8, 7) to the tip at (14, 1): "along" grows to the top right, "perp" across it
    for y in range(16):
        for x in range(16):
            along = x - y
            perp = (x + y) - 15
            w = _blade_half_width(along)
            if w < 0 or abs(perp) > w * 1.0 + 0.01:
                continue
            if abs(perp) > w - 0.9:
                col = STEEL_EDGE if perp > 0 else STEEL_DARK  # the rim: dark below, a little lighter above
            elif perp == 0 or (perp == -1 and along % 2 == 0):
                col = RIDGE if along > 2 else STEEL_LIGHT  # the raised ridge in the middle
            elif perp < 0:
                col = STEEL_LIGHT
            else:
                col = STEEL
            img[y, x] = col
    # the ferrule where the blade meets the handle
    for (x, y, c) in [(7, 8, BRASS), (6, 8, BRASS_DARK), (7, 9, BRASS_DARK), (8, 8, BRASS)]:
        img[y, x] = c
    # the handle down to the bottom left, rounded with a light and a dark side, a knob at the end
    for i in range(6):
        x, y = 6 - i, 9 + i
        img[y, x] = WOOD
        img[y - 1, x] = WOOD_LIGHT if i < 5 else WOOD
        img[y, x - 1] = WOOD_DARK if i < 5 else WOOD
    img[15, 0] = WOOD_DARK
    img[14, 0] = WOOD_DARK
    # a few grains on the blade
    for (x, y, c) in [(11, 5, SAND), (12, 5, SAND), (10, 6, GRAVEL), (12, 3, SAND)]:
        if img[y, x, 3] > 0:
            img[y, x] = c
    return img


def write_all() -> list:
    return [save_png(trowel_icon(), ITEM_TEX / "substrate_trowel.png")]


if __name__ == "__main__":
    for p in write_all():
        print("wrote", p)
