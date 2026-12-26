"""M84 (F8): the textured frames of our windows, so a mod that darkens textured GUI draws (Dark Mode Everywhere) darkens them too.

Our windows used to draw their panels, slot fields and separators with flat rectangles (``GuiGraphics.fill``); Dark Mode
Everywhere only swaps the shaders of textured draws, so those windows stayed light while it turned their text white. The Java
side ``client/screen/GuiSkin`` now draws them as textures that give exactly the pixels the rectangles gave:

* ``sprites/skin/panel``: the vanilla-style panel of the tank, cabinet and pond windows (black outline with rounded corners, white
  light edge, grey face, dark shadow edge), nine-sliced with a 4 px border;
* ``sprites/skin/panel_flat``: the flat panel of the device windows (grey face, 1 px white top/left, 1 px dark bottom/right);
* ``sprites/skin/slot``: the vanilla slot field (dark top/left, white bottom/right, grey inside);
* ``sprites/skin/slot_flat``: the slot field of the food and fertilizer makers (its top-right and bottom-left corner pixels grey);
* ``skin_white.png``: one white texture, tinted per draw, for every other frame, background and separator.

Each sprite is drawn here with the same rectangle sequence the Java code used (later rectangles over earlier ones), so the
look without the mod stays the same pixel for pixel (``tools/assetgen/compare_menus.py`` checks the smoke pictures).
"""
from __future__ import annotations

import json

import numpy as np

from common import GUI_TEX, save_png


def _rgba(argb: int) -> tuple:
    return ((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >> 24) & 0xFF)


class Canvas:
    def __init__(self, w: int, h: int):
        self.img = np.zeros((h, w, 4), dtype=np.uint8)

    def fill(self, x0: int, y0: int, x1: int, y1: int, argb: int) -> None:
        if x1 <= x0 or y1 <= y0:
            return
        self.img[y0:y1, x0:x1] = _rgba(argb)


def panel(w: int = 12, h: int = 12) -> np.ndarray:
    """TankScreen.panel (M62) at 0, 0."""
    c, x, y = Canvas(w, h), 0, 0
    c.fill(x + 2, y, x + w - 3, y + 1, 0xFF000000)
    c.fill(x, y + 2, x + 1, y + h - 3, 0xFF000000)
    c.fill(x + w - 1, y + 3, x + w, y + h - 2, 0xFF000000)
    c.fill(x + 3, y + h - 1, x + w - 2, y + h, 0xFF000000)
    c.fill(x + 1, y + 1, x + 2, y + 2, 0xFF000000)
    c.fill(x + w - 3, y + 1, x + w - 2, y + 2, 0xFF000000)
    c.fill(x + w - 2, y + 2, x + w - 1, y + 3, 0xFF000000)
    c.fill(x + 1, y + h - 3, x + 2, y + h - 2, 0xFF000000)
    c.fill(x + 2, y + h - 2, x + 3, y + h - 1, 0xFF000000)
    c.fill(x + w - 2, y + h - 2, x + w - 1, y + h - 1, 0xFF000000)
    c.fill(x + 2, y + 1, x + w - 3, y + 3, 0xFFFFFFFF)
    c.fill(x + 1, y + 2, x + 3, y + h - 3, 0xFFFFFFFF)
    c.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6)
    c.fill(x + w - 3, y + 3, x + w - 1, y + h - 2, 0xFF555555)
    c.fill(x + 3, y + h - 3, x + w - 1, y + h - 1, 0xFF555555)
    c.fill(x + w - 3, y + 2, x + w - 2, y + 3, 0xFFC6C6C6)
    c.fill(x + 2, y + h - 3, x + 3, y + h - 2, 0xFFC6C6C6)
    return c.img


def panel_flat(w: int = 8, h: int = 8) -> np.ndarray:
    """The device windows' panel (FoodMakerScreen and the others before M84)."""
    c = Canvas(w, h)
    c.fill(0, 0, w, h, 0xFFC6C6C6)
    c.fill(0, 0, w, 1, 0xFFFFFFFF)
    c.fill(0, 0, 1, h, 0xFFFFFFFF)
    c.fill(0, h - 1, w, h, 0xFF555555)
    c.fill(w - 1, 0, w, h, 0xFF555555)
    return c.img


def slot(s: int = 18) -> np.ndarray:
    """TankScreen.slotFrame (M62): the vanilla slot field."""
    c = Canvas(s, s)
    c.fill(0, 0, s, s, 0xFF373737)
    c.fill(1, 1, s, s, 0xFFFFFFFF)
    c.fill(1, 1, s - 1, s - 1, 0xFF8B8B8B)
    return c.img


def slot_flat(s: int = 18) -> np.ndarray:
    """FoodMakerScreen.slot / FertilizerMakerScreen.slot (before M84)."""
    c = Canvas(s, s)
    c.fill(0, 0, s, s, 0xFF8B8B8B)
    c.fill(0, 0, s - 1, 1, 0xFF373737)
    c.fill(0, 0, 1, s - 1, 0xFF373737)
    c.fill(1, s - 1, s, s, 0xFFFFFFFF)
    c.fill(s - 1, 1, s, s, 0xFFFFFFFF)
    return c.img


SPRITES = {
    "panel": (panel, 4),
    "panel_flat": (panel_flat, 1),
    "slot": (slot, 1),
    "slot_flat": (slot_flat, 1),
}


def write_all() -> list:
    out = GUI_TEX / "sprites" / "skin"
    out.mkdir(parents=True, exist_ok=True)
    written = []
    for name, (fn, border) in SPRITES.items():
        img = fn()
        h, w = img.shape[:2]
        written.append(save_png(img, out / f"{name}.png"))
        meta = out / f"{name}.png.mcmeta"
        meta.write_text(json.dumps({"gui": {"scaling": {"type": "nine_slice", "width": w, "height": h, "border": border}}}, indent=2) + "\n",
                        encoding="utf-8", newline="\n")
        written.append(meta)
    white = np.full((16, 16, 4), 255, dtype=np.uint8)
    written.append(save_png(white, GUI_TEX / "skin_white.png"))
    return written


if __name__ == "__main__":
    for p in write_all():
        print("wrote", p)
