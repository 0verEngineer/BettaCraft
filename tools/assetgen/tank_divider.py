"""M80: the tank divider item (a glass cutter: a pale glass blade with a steel edge on an iron ferrule and a wooden handle).

``py tank_divider.py`` writes ``textures/item/tank_divider.png``.
"""
from __future__ import annotations

from common import ITEM_TEX, save_png
from icons import grid

DIVIDER = [
    "................",
    "...........bbb..",
    "..........bGGGb.",
    ".........bGgGWGb",
    "........bGGgGGb.",
    ".......bGGGgGb..",
    "......beeeeeb...",
    ".....bsSsb......",
    "....bSsSb.......",
    "...hHsb.........",
    "..hHHh..........",
    ".hHHh...........",
    ".hHh............",
    ".hh.............",
    "................",
    "................",
]
DIVIDER_P = {"b": "#2a3036", "G": "#b8e2ec", "g": "#8cc4d4", "W": "#f2fbff", "e": "#d9dee3",
             "S": "#c9cfd5", "s": "#8a939c", "H": "#8b5e34", "h": "#5e3d20"}


def write_all() -> list:
    return [save_png(grid(DIVIDER, DIVIDER_P), ITEM_TEX / "tank_divider.png")]


if __name__ == "__main__":
    for p in write_all():
        print(p)
