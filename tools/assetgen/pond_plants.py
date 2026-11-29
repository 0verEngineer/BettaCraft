"""M71 part C assets: the pond plants (water lilies, lotus, yellow pond lily, flowering rush, cattail, common reed, marsh marigold,
pickerelweed, yellow flag, mare's tail, water soldier, water violet, arrowhead).

Coloured cross textures seen from the side (16x16; the tall plants 16x32, split into ``_bottom`` and ``_top``), in three looks:
``_young`` (a small plant, one block), grown and ``_flower`` (flowering); the floating-leaf plants have a top view of their pads
(``_pad``) and a side view of the flower (``_flower``). Drawn at 8x with polygons and reduced with a coverage vote (binary alpha
for the cutout layer). Also the item icons (``textures/item/<id>``) and the template models (``models/block/template_pond_*``)
the datagen gives the textures to (``DataGenM71Plants``).

Run from the repo root:  py tools/assetgen/pond_plants.py
"""
from __future__ import annotations

import json
import math

import numpy as np
from PIL import Image, ImageDraw

from common import BLOCK_TEX, ITEM_TEX, RES, save_png

K = 8
MODELS = RES / "assets" / "bettacraft" / "models" / "block"


def rgb(h: int, f: float = 1.0) -> tuple:
    return tuple(int(max(0, min(255, ((h >> s) & 255) * f))) for s in (16, 8, 0)) + (255,)


class Canvas:
    def __init__(self, w: int, h: int, seed: int):
        self.w, self.h = w, h
        self.img = Image.new("RGBA", (w * K, h * K), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.img)
        self.r = np.random.default_rng(seed)

    def p(self, pts):
        return [(float(x) * K, float(y) * K) for x, y in pts]

    def poly(self, pts, col):
        self.d.polygon(self.p(pts), fill=col)

    def line(self, pts, width, col):
        self.d.line(self.p(pts), fill=col, width=max(1, int(width * K)), joint="curve")

    def ellipse(self, cx, cy, rx, ry, col):
        self.d.ellipse([(cx - rx) * K, (cy - ry) * K, (cx + rx) * K, (cy + ry) * K], fill=col)

    def leaf(self, x0, y0, ang, length, width, col, profile="lance", droop=0.0, steps=24, rib=None):
        """A leaf from (x0, y0) along a curved midline; ang 0 = straight up, radians to the right."""
        mid, left, right = [], [], []
        x, y = x0, y0
        for i in range(steps + 1):
            t = i / steps
            a = ang + droop * t * t * (1 if ang >= 0 else -1)
            if i > 0:
                x += math.sin(a) * length / steps
                y -= math.cos(a) * length / steps
            mid.append((x, y))
            w = width * prof(profile, t)
            nx, ny = math.cos(a), math.sin(a)
            left.append((x - nx * w / 2, y - ny * w / 2))
            right.append((x + nx * w / 2, y + ny * w / 2))
        self.poly(left + right[::-1], col)
        if rib is not None and width >= 2:
            self.line(mid[: int(steps * 0.8)], 0.35, rib)
        return mid

    def reduce(self) -> np.ndarray:
        a = np.asarray(self.img, np.float64) / 255
        a = a.reshape(self.h, K, self.w, K, 4)
        cov = a[..., 3].mean(axis=(1, 3))
        col = (a[..., :3] * a[..., 3:4]).sum(axis=(1, 3)) / np.maximum(a[..., 3].sum(axis=(1, 3))[..., None], 1e-6)
        noise = (self.r.random((self.h, self.w)) - 0.5) * 0.05
        out = np.zeros((self.h, self.w, 4))
        out[..., :3] = np.clip(col + noise[..., None], 0, 1)
        out[..., 3] = cov >= 0.42
        out[..., :3] *= out[..., 3:4]
        return out


def prof(p, t):
    if p == "lance":
        return math.sin(math.pi * min(1, t * 1.05)) ** 0.7 if t < 0.95 else 0.15
    if p == "sword":
        return 1.0 if t < 0.75 else max(0.05, (1 - t) / 0.25)
    if p == "blade":
        return max(0.08, 1 - t ** 1.6)
    if p == "round":
        return math.sqrt(max(0.0, math.sin(math.pi * t)))
    return 1.0


def jit(c: Canvas, base: int, spread: float = 0.12) -> tuple:
    return rgb(base, 1 + (c.r.random() - 0.5) * spread)


# ---------------------------------------------------------------------------------------------------------------- the plants
# Each function draws onto a canvas of 16 x H (H = 32 for the tall plants, 16 for the others); the foot is at y = H.

def cattail(c: Canvas, stage: str):
    H = c.h
    n = 6 if stage == "young" else 8
    for i in range(n):
        x = 5.5 + i * (5 / max(1, n - 1)) + c.r.random() * 0.6
        ang = (i - (n - 1) / 2) * 0.09 + (c.r.random() - 0.5) * 0.12
        ln = (H - 4) * (0.8 + c.r.random() * 0.2)
        c.leaf(x, H, ang, ln, 1.7, jit(c, 0x5E8A3A), "blade", droop=0.25)
    if stage == "young":
        return
    c.line([(8.4, H), (8.6, 3)], 0.8, rgb(0x7E8A4A))
    cob = 0x6B4226 if stage == "flower" else 0x7A9A4A
    c.ellipse(8.5, 9.5, 1.3, 4.2, rgb(cob))
    c.ellipse(8.2, 8.5, 0.5, 2.8, rgb(cob, 1.25))
    c.line([(8.6, 5), (8.7, 1.2)], 0.5, rgb(0x9A8A5A))


def common_reed(c: Canvas, stage: str):
    H = c.h
    stems = [3.8, 6.5, 9.2, 12.0] if stage != "young" else [5.5, 8.5, 11.0]
    for k, x in enumerate(stems):
        top = 3.5 + c.r.random() * 3 if stage != "young" else 2 + c.r.random() * 3
        lean = (c.r.random() - 0.5) * 1.6
        c.line([(x, H), (x + lean * 0.5, (H + top) / 2), (x + lean, top)], 0.7, rgb(0x8AA050))
        for j, y in enumerate(np.arange(H - 3, top + 4, -3.6)):
            t = (H - y) / (H - top)
            sx = x + lean * t
            side = 1 if (j + k) % 2 else -1
            c.leaf(sx, y, side * (0.5 + c.r.random() * 0.2), 6.0, 1.4, jit(c, 0x6A9A44), "lance", droop=0.9)
        if stage == "flower":
            px, py = x + lean, top
            for m in range(9):
                a = 0.5 + (c.r.random() - 0.5) * 1.6 + (0.6 if lean > 0 else -0.6)
                c.leaf(px, py + 0.5, a, 3.5 + c.r.random() * 2, 1.0, jit(c, 0x8A6A60, 0.25), "lance", droop=0.8)


def flowering_rush(c: Canvas, stage: str):
    H = c.h
    n = 7
    for i in range(n):
        x = 6 + i * 0.7 + c.r.random() * 0.5
        ang = (i - n / 2) * 0.12 + (c.r.random() - 0.5) * 0.15
        c.leaf(x, H, ang, (H - 6) * (0.75 + c.r.random() * 0.25) if stage != "young" else H - 3, 1.0, jit(c, 0x5E8E3E), "blade", droop=0.5)
    if stage == "young":
        return
    c.line([(8.5, H), (8.4, 4)], 0.7, rgb(0x6E9A48))
    for m in range(9):
        a = (m - 4) * 0.33
        ex, ey = 8.4 + math.sin(a) * 3.2, 4 - math.cos(a) * 2.6
        c.line([(8.4, 4), (ex, ey)], 0.35, rgb(0x7EA050))
        if stage == "flower":
            c.ellipse(ex, ey, 0.95, 0.85, jit(c, 0xE89AB4, 0.15))
            c.ellipse(ex, ey, 0.35, 0.35, rgb(0xB04A6A))
        else:
            c.ellipse(ex, ey, 0.5, 0.6, rgb(0x8AA858))


def pickerelweed(c: Canvas, stage: str):
    H = c.h
    leaves = [(4.5, -0.25), (7.5, 0.05), (10.5, 0.22), (12.5, 0.4)] if stage != "young" else [(6, -0.2), (9, 0.1), (11, 0.3)]
    for x, a in leaves:
        ln = (H * 0.55 if stage != "young" else H * 0.45) * (0.8 + c.r.random() * 0.3)
        mid = c.leaf(x, H, a, ln, 0.9, rgb(0x5A8A3A), "sword")
        tx, ty = mid[-1]
        c.leaf(tx, ty + 2, a * 1.5, 7.5 if stage != "young" else 5.0, 6.0 if stage != "young" else 4.2, jit(c, 0x4E8A3A), "round", rib=rgb(0x7AAA5A))
    if stage == "young":
        return
    c.line([(8.2, H), (8.3, 9)], 0.7, rgb(0x6A9A44))
    col = 0x6A6AE0 if stage == "flower" else 0x7A9A50
    for y in np.arange(9.5, 2.5, -0.9):
        for dx in (-1.0, 0, 1.0):
            c.ellipse(8.3 + dx * (0.9 + (9.5 - y) * -0.06), y + c.r.random() * 0.3, 0.7, 0.55, jit(c, col, 0.2))


def yellow_flag_iris(c: Canvas, stage: str):
    H = c.h
    n = 7 if stage != "young" else 5
    for i in range(n):
        x = 6 + i * (4.5 / n)
        ang = (i - (n - 1) / 2) * 0.13
        ln = (H - 6) * (0.75 + c.r.random() * 0.25) if stage != "young" else H - 2
        c.leaf(x, H, ang, ln, 2.3, jit(c, 0x5E8A5A), "sword", droop=0.12)
    if stage == "young":
        return
    for fx, fy in ((5.0, 5.5), (11.5, 3.5)):
        c.line([(fx + 2, H), (fx, fy + 2)], 0.6, rgb(0x6E9A50))
        if stage == "flower":
            for a in (-1.5, 1.5):
                c.leaf(fx, fy + 1, a, 3.0, 2.2, rgb(0xF2D23A), "round", droop=1.0)
            c.leaf(fx, fy + 1, 0, 2.8, 1.6, rgb(0xF6DC50), "lance")
            c.line([(fx - 1.2, fy + 1.6), (fx - 2.0, fy + 2.4)], 0.3, rgb(0x9A6A2A))
            c.line([(fx + 1.2, fy + 1.6), (fx + 2.0, fy + 2.4)], 0.3, rgb(0x9A6A2A))
        else:
            c.leaf(fx, fy + 2, 0, 2.5, 1.0, rgb(0x7AA050), "lance")


def arrowhead(c: Canvas, stage: str):
    H = c.h
    leaves = [(5.0, -0.12), (8, 0.0), (11.0, 0.14)] if stage != "young" else [(6, -0.1), (10, 0.1)]
    for x, a in leaves:
        ln = (H * 0.5 if stage != "young" else H * 0.45) * (0.85 + c.r.random() * 0.3)
        mid = c.leaf(x, H, a, ln, 0.9, rgb(0x6A9A44), "sword")
        tx, ty = mid[-1]
        s = 1.35 if stage != "young" else 0.9
        # an arrow: the blade up, two lobes down
        col = jit(c, 0x5A9A3A)
        c.poly([(tx - 3.0 * s, ty + 3.6 * s), (tx - 0.9 * s, ty - 2.5 * s), (tx, ty - 5.0 * s), (tx + 0.9 * s, ty - 2.5 * s), (tx + 3.0 * s, ty + 3.6 * s), (tx, ty + 1.0 * s)], col)
        c.line([(tx, ty + 0.5), (tx, ty - 4 * s)], 0.3, rgb(0x7EB25A))
    if stage == "young":
        return
    c.line([(9.5, H), (9.6, 2)], 0.8, rgb(0x6E9A48))
    for y in (3.0, 6.5, 10.0):
        for dx in (-1.7, 1.7):
            if stage == "flower":
                c.ellipse(9.6 + dx, y, 1.0, 0.9, rgb(0xF4F4EE))
                c.ellipse(9.6 + dx, y, 0.35, 0.35, rgb(0x7A3A6A))
            else:
                c.ellipse(9.6 + dx * 0.7, y, 0.5, 0.5, rgb(0x8AAA5A))


def mares_tail(c: Canvas, stage: str):
    H = c.h
    stems = [4.0, 8.0, 12.0] if stage != "young" else [5.5, 10.0]
    for k, x in enumerate(stems):
        top = 2 + c.r.random() * 4 if stage != "young" else 3 + c.r.random() * 3
        c.line([(x, H), (x + 0.3, top)], 0.7, rgb(0x5E8A3A))
        for y in np.arange(H - 1.0 - k * 0.7, top + 0.5, -2.3):
            near_top = y < top + 3
            col = jit(c, 0x8ABA5A if near_top else 0x6AA04A, 0.1)
            ln = 1.2 if near_top else 1.9
            c.leaf(x + 0.15, y + 0.4, -0.85, ln, 0.65, col, "lance")
            c.leaf(x + 0.15, y + 0.4, 0.85, ln, 0.65, col, "lance")


def sacred_lotus(c: Canvas, stage: str):
    H = c.h
    if stage == "young":
        c.line([(7, H), (6, 8)], 0.8, rgb(0x6A8A4A))
        c.line([(9, H), (10.5, 10)], 0.8, rgb(0x6A8A4A))
        c.ellipse(6, 7.5, 4.0, 1.4, rgb(0x5E9A6A))
        c.ellipse(10.5, 9.5, 3.0, 1.1, rgb(0x6AA678))
        return
    c.line([(6.5, H), (5.5, 7)], 0.9, rgb(0x6A8A4A))
    c.line([(9.5, H), (11.0, 13)], 0.9, rgb(0x6A8A4A))
    c.line([(8.0, H), (8.4, 3)], 0.8, rgb(0x6A8A4A))
    # the leaves: big round discs seen from the side, cupped
    c.ellipse(5.3, 7.2, 5.0, 1.8, rgb(0x5E9A6A))
    c.ellipse(5.3, 6.6, 3.8, 0.9, rgb(0x78B080))
    c.ellipse(11.2, 13.0, 4.2, 1.5, rgb(0x5A9466))
    c.ellipse(11.2, 12.5, 3.0, 0.7, rgb(0x74AC7E))
    if stage == "flower":
        for a in (-1.0, -0.5, 0.0, 0.5, 1.0):
            c.leaf(8.4, 4.4, a, 3.6, 2.2, rgb(0xF2A6C4), "lance")
        for a in (-0.25, 0.25):
            c.leaf(8.4, 4.4, a, 2.8, 1.6, rgb(0xE0607E), "lance")
        c.ellipse(8.4, 3.2, 1.0, 0.5, rgb(0xE8C84A))
    else:
        c.leaf(8.4, 4.5, 0, 3.2, 2.2, rgb(0xD8A0A8), "lance")


def marsh_marigold(c: Canvas, stage: str):
    H = c.h
    s = 0.65 if stage == "young" else 1.0
    for x, y, r in ((4.5, 11.5, 3.0), (11.5, 11.0, 3.0), (8.0, 9.5, 3.2), (6.0, 13.5, 2.6), (10.5, 13.8, 2.5)):
        yy = H - (H - y) * s
        c.line([(8, H), (8 + (x - 8) * s, yy)], 0.5, rgb(0x5A8A3A))
        c.ellipse(8 + (x - 8) * s, yy, r * s, r * 0.75 * s, jit(c, 0x3E7A2E))
        c.ellipse(8 + (x - 8) * s - r * 0.3 * s, yy - r * 0.25 * s, r * 0.3 * s, r * 0.2 * s, rgb(0x6AA05A))
    if stage != "flower":
        return
    for x, y in ((5.5, 5.0), (10.5, 4.0), (8.0, 6.5), (12.5, 6.8)):
        c.line([(8, 12), (x, y + 1)], 0.4, rgb(0x5A8A3A))
        c.ellipse(x, y, 1.6, 1.2, rgb(0xF6D02A))
        c.ellipse(x, y - 0.3, 0.7, 0.4, rgb(0xD8A020))


def water_soldier(c: Canvas, stage: str):
    H = c.h
    s = 0.6 if stage == "young" else 1.0
    n = 11
    for i in range(n):
        a = (i - (n - 1) / 2) * 0.2
        ln = (12.5 - abs(a) * 3.5) * s * (0.85 + c.r.random() * 0.2)
        c.leaf(8 + a * 0.8, H, a, ln, 1.9 * s + 0.3, jit(c, 0x4E8A3E), "blade", droop=0.15)
    if stage == "flower":
        c.line([(8.3, H - 4), (8.4, 4)], 0.5, rgb(0x6A9A44))
        for a in (-1.2, 0, 1.2):
            c.leaf(8.4, 4.2, a, 1.8, 1.6, rgb(0xF6F4EE), "round")
        c.ellipse(8.4, 3.9, 0.4, 0.35, rgb(0xE8C84A))


def water_violet(c: Canvas, stage: str):
    H = c.h
    s = 0.65 if stage == "young" else 1.0
    for x in (4.0, 7.0, 10.0, 12.5):
        top = H - 7 * s
        c.line([(8, H), (x, top)], 0.45, rgb(0x5E9A40))
        for t in np.linspace(0.2, 0.95, 6):
            px, py = 8 + (x - 8) * t, H - (H - top) * t
            c.line([(px - 1.3 * s, py - 0.5), (px + 1.3 * s, py + 0.5)], 0.3, rgb(0x6AAA4A))
    if stage == "young":
        return
    c.line([(8.2, H - 2), (8.4, 1.5)], 0.5, rgb(0x7A9A50))
    if stage == "flower":
        for y in (2.0, 4.5, 7.0):
            for dx in (-1.6, 0, 1.6):
                c.ellipse(8.4 + dx, y + (0.6 if dx else 0), 1.0, 0.85, rgb(0xD8C4EE))
                c.ellipse(8.4 + dx, y, 0.3, 0.3, rgb(0xE8C84A))


# ---------------------------------------------------------------------------------------------------------------- floating leaves

LILY_FLOWERS = {"white": (0xF6F4EE, 0xFFFFFF), "pink": (0xF2A8C0, 0xFAD0DE), "red": (0xD83A50, 0xF06A7A), "yellow": (0xF2D85A, 0xFAE88A)}


def pad(c: Canvas, base: int, oval: float, young: bool):
    """Top view: one big leaf with its notch and a small one (none while young)."""
    leaves = [(8.0, 8.0, 6.6, 0.4)] if not young else [(8.0, 8.0, 3.6, 1.2)]
    if not young:
        leaves.append((3.6, 12.2, 3.2, 2.6))
    for cx, cy, r, rot in leaves:
        pts = []
        for i in range(48):
            a = rot + 0.32 + i / 47 * (2 * math.pi - 0.64)
            pts.append((cx + math.cos(a) * r, cy + math.sin(a) * r * oval))
        pts.append((cx, cy))
        c.poly(pts, jit(c, base, 0.08))
        for k in range(7):
            a = rot + 0.6 + k * (2 * math.pi - 1.2) / 6
            c.line([(cx, cy), (cx + math.cos(a) * r * 0.85, cy + math.sin(a) * r * 0.85 * oval)], 0.3, rgb(base, 1.22))


def lily_flower(c: Canvas, col: int, tip: int):
    for a in (-1.15, -0.75, -0.4, 0.4, 0.75, 1.15):
        c.leaf(8, 12.5, a, 5.2, 2.2, rgb(col, 0.92), "lance")
    for a in (-0.5, -0.15, 0.15, 0.5):
        c.leaf(8, 12.5, a, 6.0, 2.0, rgb(tip), "lance")
    c.ellipse(8, 11.0, 1.6, 0.7, rgb(0xE8C030))


def nuphar_flower(c: Canvas):
    c.line([(8, 16), (8.3, 10.5)], 0.6, rgb(0x6A9A44))
    c.ellipse(8.3, 9.0, 2.2, 1.9, rgb(0xF2CA2A))
    c.ellipse(8.3, 8.2, 1.0, 0.6, rgb(0xC89A1A))


# ---------------------------------------------------------------------------------------------------------------- output

TALL = {"sacred_lotus": sacred_lotus, "flowering_rush": flowering_rush, "cattail": cattail, "common_reed": common_reed,
        "pickerelweed": pickerelweed, "yellow_flag_iris": yellow_flag_iris, "mares_tail": mares_tail, "arrowhead": arrowhead}
LOW = {"marsh_marigold": marsh_marigold, "water_soldier": water_soldier, "water_violet": water_violet}
FLOATING = {"water_lily_white": "white", "water_lily_pink": "pink", "water_lily_red": "red", "water_lily_yellow": "yellow",
            "yellow_pond_lily": None}


def seed(name: str, k: int) -> int:
    return sum(ord(ch) * (i + 1) for i, ch in enumerate(name)) * 7 + k


def icon_from(hi: Image.Image, w: int, h: int) -> np.ndarray:
    """A 16x16 icon of a hi-res drawing (w x h pixels of the texture): scaled to fit, centred, coverage vote."""
    scale = min(16 / w, 16 / h)
    tw, th = max(1, round(w * scale * 1.25 if h > w else w * scale)), round(h * scale)
    tw = min(16, tw)
    c = Canvas(16, 16, 1)
    small = hi.resize((tw * K, th * K), Image.LANCZOS)
    c.img.alpha_composite(small, ((16 - tw) * K // 2, (16 - th) * K))
    return c.reduce()


def textures() -> list:
    out = []
    for name, fn in TALL.items():
        for stage in ("young", "grown", "flower"):
            c = Canvas(16, 16 if stage == "young" else 32, seed(name, 1 if stage == "young" else 2))
            fn(c, stage)
            t = c.reduce()
            if stage == "young":
                out.append(save_png(t, BLOCK_TEX / f"pond_{name}_young.png"))
            else:
                suffix = "" if stage == "grown" else "_flower"
                out.append(save_png(t[16:], BLOCK_TEX / f"pond_{name}_bottom.png") if stage == "grown" else None)
                out.append(save_png(t[:16], BLOCK_TEX / f"pond_{name}_top{suffix}.png"))
                if stage == "flower":
                    out.append(save_png(t[:16], ITEM_TEX / f"{name}.png"))  # like the vanilla tall flowers: the top
    for name, fn in LOW.items():
        for stage in ("young", "grown", "flower"):
            c = Canvas(16, 16, seed(name, {"young": 1, "grown": 2, "flower": 2}[stage]))
            fn(c, stage)
            suffix = {"young": "_young", "grown": "", "flower": "_flower"}[stage]
            out.append(save_png(c.reduce(), BLOCK_TEX / f"pond_{name}{suffix}.png"))
            if stage == "flower":
                out.append(save_png(c.reduce(), ITEM_TEX / f"{name}.png"))
    for name, colour in FLOATING.items():
        base = 0x5A8A2E if colour is None else 0x4A6A2E if colour == "red" else 0x3E7A2A
        oval = 0.8 if colour is None else 1.0
        p = Canvas(16, 16, seed(name, 3))
        pad(p, base, oval, False)
        out.append(save_png(p.reduce(), BLOCK_TEX / f"pond_{name}_pad.png"))
        f = Canvas(16, 16, seed(name, 4))
        if colour is None:
            nuphar_flower(f)
        else:
            lily_flower(f, *LILY_FLOWERS[colour])
        out.append(save_png(f.reduce(), BLOCK_TEX / f"pond_{name}_flower.png"))
        # the icon: the pad from above with the flower on it
        ic = Canvas(16, 16, seed(name, 5))
        pad(ic, base, oval, False)
        ic.img.alpha_composite(f.img.resize((11 * K, 11 * K), Image.LANCZOS), (int(2.5 * K), int(1.5 * K)))
        out.append(save_png(ic.reduce(), ITEM_TEX / f"{name}.png"))
    return [o for o in out if o is not None]


def _cross(lo, hi, h, tex="#cross"):
    els = []
    for x0, z0, x1, z1 in ((lo, lo, hi, hi), (lo, hi, hi, lo)):
        els.append({"from": [x0, 0, 8], "to": [x1, h, 8], "rotation": {"origin": [8, 8, 8], "axis": "y", "angle": 45 if z0 == lo else -45, "rescale": True},
                    "shade": False, "faces": {"north": {"uv": [0, 16 - h, 16, 16] if h < 16 else [0, 0, 16, 16], "texture": tex},
                                              "south": {"uv": [0, 16 - h, 16, 16] if h < 16 else [0, 0, 16, 16], "texture": tex}}})
    return els


def _plane(lo, hi, tex="#pad"):
    return {"from": [lo, 0.25, lo], "to": [hi, 0.25, hi], "faces": {"up": {"uv": [0, 0, 16, 16], "texture": tex},
                                                                  "down": {"uv": [0, 16, 16, 0], "texture": tex}}}


def _model(elements, particle):
    m = {"ambientocclusion": False, "render_type": "minecraft:cutout", "textures": {"particle": particle}}
    if elements is not None:
        m["elements"] = elements
    return m


def templates() -> list:
    t = {
        "template_pond_cross": _model(_cross(0.8, 15.2, 16), "#cross"),
        "template_pond_empty": _model([], "#particle"),
        "template_pond_pad": _model([_plane(0, 16)], "#pad"),
        "template_pond_pad_young": _model([_plane(3, 13)], "#pad"),
        "template_pond_pad_flower": _model([_plane(0, 16)] + [dict(e, **{"from": [round(e["from"][0] * 0.6 + 3.2, 2), 0.25, 8], "to": [round(e["to"][0] * 0.6 + 3.2, 2), 9.85, 8]})
                                                               for e in _cross(0.8, 15.2, 16, "#flower")], "#pad"),
    }
    out = []
    for name, m in t.items():
        p = MODELS / f"{name}.json"
        p.write_text(json.dumps(m, indent=2) + "\n", encoding="utf-8")
        out.append(p)
    return out


def main():
    for p in textures() + templates():
        print(p)


if __name__ == "__main__":
    main()
