"""M79.6: textures of the culture jars set down on a block (``block/culture_jar_*``).

A shared glass shell (mostly clear, a bright edge and rim), two lids (cork for the water cultures, a cloth with a band for the
insects) and one content texture per kind, unripe and ripe. Ripe water cultures are cloudy and full of specks; ripe insect jars
teem. The datagen (``DataGenM796``) maps each texture over a whole face of the jar elements. Procedural and deterministic.

Run alone:  py tools/assetgen/culture_jars.py
"""
from __future__ import annotations

import numpy as np

from common import BLOCK_TEX, save_png

N = 16


def _rgb(h: str) -> np.ndarray:
    h = h.lstrip("#")
    return np.array([int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16)], np.float64)


def _rng(seed: int):
    return np.random.default_rng(seed)


def _out(rgb: np.ndarray, alpha) -> np.ndarray:
    img = np.zeros((N, N, 4), np.uint8)
    img[..., :3] = np.clip(np.rint(rgb), 0, 255).astype(np.uint8)
    img[..., 3] = np.clip(np.rint(alpha), 0, 255).astype(np.uint8)
    return img


def glass() -> np.ndarray:
    """Clear glass with a faint blue tint, a bright stripe at the left, a darker one at the right and a rim at the top."""
    rgb = np.tile(_rgb("#dceef4"), (N, N, 1))
    a = np.full((N, N), 46.0)
    a[:, 0] = 120
    a[:, 15] = 110
    rgb[:, 15] = _rgb("#9cc0cc")
    a[:, 2] = 150  # the highlight
    rgb[:, 2] = _rgb("#ffffff")
    a[:, 3] = 90
    a[0, :] = 150  # the rim
    a[15, :] = 120  # the foot
    rgb[15, :] = _rgb("#b8d4dc")
    return _out(rgb, a)


def cork() -> np.ndarray:
    rng = _rng(7961)
    base = _rgb("#b8874e")
    rgb = np.tile(base, (N, N, 1)) + rng.normal(0, 10, (N, N, 1))
    for _ in range(22):
        x, y = rng.integers(0, N, 2)
        rgb[y, x] = _rgb("#7a5430") if rng.random() < 0.6 else _rgb("#d8aa6e")
    rgb[0, :] = _rgb("#d2a066")
    rgb[15, :] = _rgb("#8a6036")
    return _out(rgb, np.full((N, N), 255.0))


def cloth() -> np.ndarray:
    """A white gauze held by a dark band (the lid of the insect jars)."""
    rgb = np.tile(_rgb("#ece8dc"), (N, N, 1))
    yy, xx = np.mgrid[0:N, 0:N]
    rgb[(xx % 2 == 0) & (yy % 2 == 0)] = _rgb("#c8c2b0")
    rgb[11:14, :] = _rgb("#4a3a2a")  # the band
    rgb[12, ::3] = _rgb("#6a5640")
    return _out(rgb, np.full((N, N), 255.0))


def _water(top: str, bottom: str, specks: list[tuple[str, int]], seed: int, cloud: float = 0.0, settled: tuple[str, int] | None = None):
    """Water from {top} to {bottom}, specks scattered, an optional cloud (milky) and a settled layer at the bottom."""
    rng = _rng(seed)
    t, b = _rgb(top), _rgb(bottom)
    f = (np.arange(N) / (N - 1))[:, None, None]
    rgb = t * (1 - f) + b * f + rng.normal(0, 4, (N, N, 1))
    if cloud > 0:
        noise = rng.random((N, N, 1))
        rgb = rgb * (1 - cloud * noise) + _rgb("#f2f4e6") * cloud * noise
    if settled:
        col, rows = settled
        for y in range(N - rows, N):
            for x in range(N):
                if rng.random() < 0.8:
                    rgb[y, x] = _rgb(col) + rng.normal(0, 12, 3)
    for col, count in specks:
        for _ in range(count):
            x, y = rng.integers(0, N, 2)
            rgb[y, x] = _rgb(col)
    return _out(rgb, np.full((N, N), 255.0))


def _insects(ground: str, ground_rows: int, bug: dict, count: int, seed: int, food: str | None = None):
    """An insect jar: pale air above a floor ({ground}, egg crate or fruit medium) with {count} insects on the glass."""
    rng = _rng(seed)
    rgb = np.tile(_rgb("#d6e4dc"), (N, N, 1)) + rng.normal(0, 3, (N, N, 1))
    for y in range(N - ground_rows, N):
        for x in range(N):
            rgb[y, x] = _rgb(ground) + rng.normal(0, 10, 3)
    if food:
        for x in range(2, 13, 5):
            rgb[N - ground_rows - 1, x:x + 3] = _rgb(food)
    for _ in range(count):
        x, y = int(rng.integers(1, N - 3)), int(rng.integers(1, N - ground_rows))
        for (dx, dy), key in bug.items():
            if 0 <= x + dx < N and 0 <= y + dy < N:
                rgb[y + dy, x + dx] = _rgb(key)
    return _out(rgb, np.full((N, N), 255.0))


CRICKET = {(0, 0): "#3a2410", (1, 0): "#6a4424", (2, 0): "#8a5a30", (0, 1): "#2a1a0c", (2, 1): "#2a1a0c"}
FLY = {(0, 0): "#c02a1a", (1, 0): "#5a4426", (2, 0): "#c02a1a"}


def contents() -> dict[str, np.ndarray]:
    return {
        # infusoria: swamp water with leaf bits -> milky green, full of specks
        "infusoria": _water("#7c8a4a", "#56632e", [("#4c8c2c", 6)], 7962, settled=("#3a6e22", 2)),
        "infusoria_ripe": _water("#c4d49a", "#a2b676", [("#f4f8e4", 26)], 7963, cloud=0.35),
        # M84.1 (F2): hay infusion: tea-brown water with hay at the bottom -> cloudy, full of specks
        "hay_infusion": _water("#a89a5a", "#8c7e44", [("#d8c070", 5)], 8411, settled=("#c8b060", 2)),
        "hay_infusion_ripe": _water("#c8c08a", "#aaa26a", [("#f4f0dc", 24)], 8412, cloud=0.35),
        # artemia: salt water with brown cysts at the bottom -> orange nauplii everywhere
        "artemia": _water("#8cc4f0", "#5ea2e0", [("#8a5a2a", 3)], 7964, settled=("#8a5a2a", 2)),
        "artemia_ripe": _water("#9ccaf0", "#6aa8e0", [("#f08a2a", 22), ("#d8661a", 16)], 7965, cloud=0.15),
        # rotifers: green water with a few pale specks -> paler, teeming
        "rotifer": _water("#5cae7c", "#3f9064", [("#e8f4dc", 5)], 7966),
        "rotifer_ripe": _water("#a4c87c", "#88b062", [("#fbfcf0", 30), ("#f0f4d8", 14)], 7967, cloud=0.3),
        # phytoplankton: clear salt water with a green haze settling -> dense green-teal
        "phytoplankton": _water("#86bcc8", "#62a2b4", [("#3f9a5a", 5)], 7968, settled=("#2e7a46", 2)),
        "phytoplankton_ripe": _water("#4ca070", "#2c744e", [("#7ccc94", 14)], 7969, cloud=0.1),
        # green water: pale, still clear -> deep green soup
        "green_water": _water("#a2c48a", "#86ad6a", [("#f0f0e8", 4)], 7970),
        "green_water_ripe": _water("#5aa832", "#3a7a1e", [("#8ac85a", 16)], 7971, cloud=0.08),
        # crickets: an egg crate with a few crickets -> many
        "cricket": _insects("#b8a888", 5, CRICKET, 2, 7972, food="#4a8a2a"),
        "cricket_ripe": _insects("#b8a888", 5, CRICKET, 9, 7973, food="#4a8a2a"),
        # fruit flies: yellow fruit medium with a few flies -> a cloud of them
        "fruit_fly": _insects("#e6c860", 4, FLY, 3, 7974, food="#c84a30"),
        "fruit_fly_ripe": _insects("#e6c860", 4, FLY, 22, 7975, food="#c84a30"),
    }


def write_all():
    out = [save_png(glass(), BLOCK_TEX / "culture_jar_glass.png"), save_png(cork(), BLOCK_TEX / "culture_jar_cork.png"),
           save_png(cloth(), BLOCK_TEX / "culture_jar_cloth.png")]
    for name, img in contents().items():
        out.append(save_png(img, BLOCK_TEX / f"culture_jar_{name}.png"))
    return out


if __name__ == "__main__":
    for p in write_all():
        print(p)
