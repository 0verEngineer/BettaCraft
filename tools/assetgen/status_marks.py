"""M82.1: the status marks of the animal lists (7 x 7 GUI sprites, drawn behind the names in the tank and pond menus).

hungry: a fish bone; sick: a red cross; gravid: an egg; stressed: a murky drop of bad water. Every mark has a 1 px dark
outline so it reads on the dark list and on the light selection bar. The Java side is ``client/screen/StatusMarkIcons``
(sprites ``bettacraft:status/<name>``).
"""
from __future__ import annotations

import numpy as np

from common import GUI_TEX, save_png

# '.' clear, 'o' outline, letters: colours of the mark
PALETTE = {
    "o": (0x1C, 0x16, 0x12, 255),
    "b": (0xEE, 0xE4, 0xC8, 255),  # bone
    "B": (0xC8, 0xB8, 0x90, 255),  # bone shade
    "w": (0xFF, 0xFF, 0xFF, 255),
    "r": (0xE8, 0x30, 0x30, 255),  # cross
    "R": (0xB0, 0x18, 0x18, 255),
    "p": (0xF0, 0x90, 0xE8, 255),  # egg
    "P": (0xC0, 0x60, 0xC0, 255),
    "h": (0xFF, 0xE0, 0xFF, 255),  # egg highlight
    "g": (0x9C, 0xA8, 0x3C, 255),  # murky water
    "G": (0x6C, 0x74, 0x20, 255),
    "l": (0xD8, 0xE0, 0x90, 255),  # drop highlight
}

MARKS = {
    # a fish bone: tail at the left, spine, ribs, the skull at the right (with a shadow instead of an outline)
    "hungry": [
        ".......",
        ".b.b.b.",
        "Bb.b.bb",
        "bbbbbbb",
        "Bb.b.bb",
        ".b.b.b.",
        ".......",
    ],
    "sick": [
        "..ooo..",
        "..oro..",
        "ooorooo",
        "orrrrRo",
        "oooRooo",
        "..oRo..",
        "..ooo..",
    ],
    "gravid": [
        "..ooo..",
        ".ohppo.",
        "ohhpppo",
        "ohppppo",
        "opppppo",
        "oPpppPo",
        ".ooooo.",
    ],
    "stressed": [
        "...o...",
        "..ogo..",
        ".oglgo.",
        "oglggGo",
        "ogggGGo",
        "oGgGGGo",
        ".ooooo.",
    ],
}


# marks drawn without an outline in their rows get a dark shadow below and right of every painted pixel
AUTO_OUTLINE = {"hungry"}


def mark(name: str, rows: list[str]) -> np.ndarray:
    img = np.zeros((7, 7, 4), dtype=np.uint8)
    for y, row in enumerate(rows):
        assert len(row) == 7, row
        for x, ch in enumerate(row):
            if ch != ".":
                img[y, x] = PALETTE[ch]
    if name in AUTO_OUTLINE:
        solid = img[:, :, 3] > 0
        for y in range(7):
            for x in range(7):
                if solid[y, x]:
                    continue
                if any(0 <= y + dy < 7 and 0 <= x + dx < 7 and solid[y + dy, x + dx] for dy, dx in ((-1, 0), (0, -1), (-1, -1))):
                    img[y, x] = PALETTE["o"]
    return img


def write_all() -> list:
    out = GUI_TEX / "sprites" / "status"
    out.mkdir(parents=True, exist_ok=True)
    return [save_png(mark(name, rows), out / f"{name}.png") for name, rows in MARKS.items()]


if __name__ == "__main__":
    for p in write_all():
        print("wrote", p)
