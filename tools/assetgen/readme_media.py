"""README / mod page media from the README smoke scene.

    gradlew buildShowcase                                      # M43: the showcase world, then
    gradlew runClient -Psmoketestm43                           # stills + frame sequences in a copy of it (background window)
    gradlew runClient -Psmoketestm43 -Pshaders                 # the stills with Complementary Reimagined (_shaders)
    py tools/assetgen/readme_media.py [run/screenshots] [docs/images]

Stills become JPEGs (scenes) or a PNG (menus), the frame sequences small looping GIFs (one global palette, unchanged
pixels transparent, so the LZW runs stay long; M76: no animated WebPs any more, no page used them). Names start with
``bettacraft-`` so the files can be reused for the CurseForge page as they are (docs/description.md links the GIFs:
the CurseForge description takes GIF, PNG and JPG).
"""
import os
import sys
import glob
import re

import numpy as np
from PIL import Image

SRC = sys.argv[1] if len(sys.argv) > 1 else 'run/screenshots'
DST = sys.argv[2] if len(sys.argv) > 2 else 'docs/images'

# still name -> (output name, crop box as fractions (l, t, r, b) of the 1600x900 shot or None, width)
STILLS = {
    'readme_room': ('bettacraft-aquarium-room', (0.02, 0.2, 0.98, 0.8), 1280),
    'readme_room_shaders': ('bettacraft-aquarium-room-shaders', (0.02, 0.2, 0.98, 0.8), 1280),
    'readme_planted': ('bettacraft-planted-tank', None, 1280),
    'readme_reef': ('bettacraft-reef-tank', None, 1280),
    'readme_varieties': ('bettacraft-betta-varieties', (0.04, 0.3, 0.96, 0.7), 1280),
    'readme_inside': ('bettacraft-tank-interior', None, 1280),
    'readme_nano': ('bettacraft-betta-nano-tank', None, 1280),
    # M30 part c: the sea giants (gradlew runClient -Psmoketestm30c)
    'bettacraft_m30c_rays_side': ('bettacraft-big-sea-tank', (0.0, 0.08, 1.0, 0.86), 1280),
    # M43: the extra tanks and the showcase rows of the media run (gradlew runClient -Psmoketestm43 [-Pshaders])
    'readme_amazon': ('bettacraft-amazon-tank', None, 1280),
    'readme_flare': ('bettacraft-betta-flaring', None, 1280),
    'readme_grow_done': ('bettacraft-growth-done', None, 1280),
    'readme_shrimp': ('bettacraft-shrimp-tank', (0.0, 0.0, 1.0, 0.82), 1280),
    'readme_terraria': ('bettacraft-terraria', None, 1280),
    'readme_paludarium': ('bettacraft-paludarium', None, 1280),
    'readme_pets': ('bettacraft-terrarium-pets', None, 1280),
    'readme_mobs_in_glass': ('bettacraft-mobs-in-glass', None, 1280),
    'readme_sea_giants': ('bettacraft-sea-giants', None, 1280),
    'readme_fresh_giants': ('bettacraft-freshwater-giants', None, 1280),
    'readme_showcase_overview': ('bettacraft-showcase-overview', None, 1280),
    # M58: the tanks, animals and devices that were missing (part m58 of the media run; part create with -Pcreate)
    'readme_m58_paludarium': ('bettacraft-paludarium-frogs', None, 1280),
    'readme_m58_mangrove': ('bettacraft-mangrove-archerfish', None, 1280),
    'readme_m58_desert': ('bettacraft-desert-terrarium', None, 1280),
    'readme_m58_seahorses': ('bettacraft-seahorse-tank', None, 1280),
    'readme_m58_swamp': ('bettacraft-swamp-frogs', None, 1280),
    'readme_m58_terrarium_plants': ('bettacraft-terrarium-plants', None, 1280),
    'readme_m58_terrarium_inside': ('bettacraft-terrarium-plants-inside', None, 1280),
    'readme_m58_sea_turtle': ('bettacraft-sea-turtle', None, 1280),
    'readme_m58_dolphin': ('bettacraft-giant-dolphin', None, 1280),
    'readme_m58_shark': ('bettacraft-giant-shark', None, 1280),
    'readme_m58_eagle_ray': ('bettacraft-giant-eagle-ray', None, 1280),
    'readme_m58_wels': ('bettacraft-giant-wels', None, 1280),
    'readme_m58_aquarist_villager': ('bettacraft-aquarist-villager', (0.08, 0.12, 0.92, 0.75), 1280),
    'readme_m58_hired_aquarist': ('bettacraft-hired-aquarist', None, 1280),
    'readme_m58_monitors': ('bettacraft-monitors', None, 1280),
    'readme_m58_wild_plants': ('bettacraft-wild-plants', None, 1280),
    'readme_m58_create_cart': ('bettacraft-create-cart', (0.15, 0.05, 0.85, 0.75), 1280),
    # M68: the one pipe system (gradlew runClient -Psmoketestm68, a 1280x960 shot): one multiblock filter for three tanks, its
    # intake and return lines and the water change controller at the filter chamber (showcase row 22)
    'bettacraft_m68_changer_at_filter_back': ('bettacraft-filter-lines', (0.0, 0.15, 1.0, 0.9), 1280),
    # 1.63: the ponds and water features in garden settings, the turtle paludarium (part ponds of the media run)
    'readme_ponds_garden': ('bettacraft-pond-garden', None, 1280),
    'readme_ponds_garden_low': ('bettacraft-pond-garden-flowers', None, 1280),
    'readme_ponds_cascade': ('bettacraft-pond-cascade', None, 1280),
    'readme_ponds_fountain': ('bettacraft-pond-fountain', None, 1280),
    'readme_ponds_spouts': ('bettacraft-pond-spouts', None, 1280),
    'readme_ponds_koi': ('bettacraft-pond-koi', None, 1280),
    'readme_ponds_under_water': ('bettacraft-pond-under-water', None, 1280),
    'readme_ponds_salt': ('bettacraft-pond-salt', None, 1280),
    'readme_ponds_winter': ('bettacraft-pond-winter', None, 1280),
    'readme_ponds_turtles': ('bettacraft-turtle-paludarium', None, 1280),
    # M79.7: the landscape tank of the showcase (trees, boulders, an arch and a mixed substrate in the miniature)
    'readme_landscape': ('bettacraft-landscape-tank', (0.08, 0.27, 0.92, 0.87), 1280),
}
# M43: every still of the room and the showcase also with Complementary Reimagined (suffix _shaders)
for _k, (_n, _b, _w) in list(STILLS.items()):
    if _k.startswith('readme_') and not _k.endswith('_shaders') and not _k.startswith('readme_menu'):
        STILLS.setdefault(_k + '_shaders', (_n + '-shaders', _b, _w))
# frame sequence -> (output name, crop fractions or None, width, frames per second, first frame, frame count)
ANIMS = {
    'planted': ('bettacraft-planted-tank-swimming', None, 600, 20, 0, 80),
    'reef': ('bettacraft-reef-tank-swimming', None, 640, 20, 0, 100),
    'inside': ('bettacraft-tank-interior-swaying', None, 440, 20, 0, 50),
    # M43
    'amazon': ('bettacraft-amazon-tank-swimming', None, 600, 20, 0, 90),
    'flare': ('bettacraft-betta-flaring', None, 560, 20, 0, 100),
    'grow': ('bettacraft-plant-growth', None, 600, 12, 0, 96),
    'shrimp': ('bettacraft-shrimp-tank-crawling', (0.0, 0.0, 1.0, 0.82), 600, 20, 0, 80),
    # M58
    'm58_paludarium': ('bettacraft-paludarium-frogs', None, 600, 20, 0, 90),
    'm58_mangrove': ('bettacraft-mangrove-archerfish', None, 600, 20, 0, 100),
    'm58_desert': ('bettacraft-desert-terrarium-walking', None, 600, 20, 0, 100),
    'm58_seahorses': ('bettacraft-seahorse-tank-swimming', None, 600, 20, 0, 100),
    # 1.63
    'ponds_cascade': ('bettacraft-pond-cascade-flowing', None, 600, 20, 0, 80),
    'ponds_fountain': ('bettacraft-pond-fountain-spraying', None, 560, 20, 0, 60),
    # M75: the pond sequences with Complementary Reimagined (gradlew runClient -Psmoketestm43 -Pshaders -Pmediaparts=ponds)
    # (fewer frames: the shaded frames compress worse, and 2 MB of 80 frames would be a small picture)
    'ponds_cascade_shaders': ('bettacraft-pond-cascade-flowing-shaders', None, 600, 20, 0, 50),
    'ponds_fountain_shaders': ('bettacraft-pond-fountain-spraying-shaders', None, 560, 20, 0, 40),
}
# M75: CurseForge takes images up to 2 MB: a GIF over it is made again narrower (5 % steps) until it fits
MAX_BYTES = 2_000_000
# M58: GUI pictures (PNG): the users tab of the tank menu (the window without the inventory), a chest of animal containers
GUI = {
    'readme_m58_menu_users': ('bettacraft-menu-users', (0.16, 0.03, 0.84, 0.67), 800),
    'readme_m58_icons': ('bettacraft-animal-icons', None, 800),
}


def crop(img, box):
    if box is None:
        return img
    w, h = img.size
    return img.crop((int(box[0] * w), int(box[1] * h), int(box[2] * w), int(box[3] * h)))


def scaled(img, width):
    if img.width == width:
        return img
    return img.resize((width, round(img.height * width / img.width)), Image.LANCZOS)


def stills():
    for key, (name, box, width) in STILLS.items():
        path = os.path.join(SRC, key + '.png')
        if not os.path.exists(path):
            continue
        img = scaled(crop(Image.open(path).convert('RGB'), box), width)
        out = os.path.join(DST, name + '.jpg')
        img.save(out, quality=88, optimize=True, progressive=True, subsampling='4:4:4')
        print(f'{out}: {os.path.getsize(out) // 1024} KB')


# the tank window without the player inventory, and the top of the handbook page (fractions of the 1600x900 shot)
MENU_BOX = (0.16, 0.03, 0.84, 0.67)  # the tank menu window without the inventory at the GUI scale of the media run (1600x900; the menu grows with the screen)
GUIDE_BOX = (0.0, 0.0, 1.0, 0.425)


def menus():
    """The betta list with its genes and the water tab side by side, the handbook page below."""
    names = ['readme_menu_bettas', 'readme_menu_water', 'readme_guide']
    if not all(os.path.exists(os.path.join(SRC, n + '.png')) for n in names):
        return
    a, b, g = (Image.open(os.path.join(SRC, n + '.png')).convert('RGB') for n in names)
    a, b, g = crop(a, MENU_BOX), crop(b, MENU_BOX), crop(g, GUIDE_BOX)
    gap = 12
    width = a.width + b.width + gap
    g = g.resize((width, round(g.height * width / g.width)), Image.LANCZOS)
    sheet = Image.new('RGB', (width + 2 * gap, a.height + g.height + 3 * gap), (24, 28, 34))
    sheet.paste(a, (gap, gap))
    sheet.paste(b, (2 * gap + a.width, gap))
    sheet.paste(g, (gap, 2 * gap + a.height))
    sheet = scaled(sheet, 1280)
    out = os.path.join(DST, 'bettacraft-menus.png')
    sheet.quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(out, optimize=True)
    print(f'{out}: {os.path.getsize(out) // 1024} KB')


def gui():
    for key, (name, box, width) in GUI.items():
        path = os.path.join(SRC, key + '.png')
        if not os.path.exists(path):
            continue
        img = Image.open(path).convert('RGB')
        if box is None:
            box = chest_box(img)
        img = scaled(crop(img, box), width)
        out = os.path.join(DST, name + '.png')
        img.quantize(256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(out, optimize=True)
        print(f'{out}: {os.path.getsize(out) // 1024} KB')


def chest_box(img):
    """The six rows of slots of a chest window in the middle of the shot (the GUI scale found from the window's size)."""
    w, h = img.size
    scale = max(1, min(w // 320, h // 240))
    left, top = (w - 176 * scale) // 2, (h - 222 * scale) // 2
    return ((left + 5 * scale) / w, (top + 15 * scale) / h, (left + 171 * scale) / w, (top + 128 * scale) / h)


def frames_of(seq, box, width, first, count):
    # only <seq>_<nnn>: the frames of ponds_cascade_shaders are not those of ponds_cascade
    files = sorted(f for f in glob.glob(os.path.join(SRC, f'readme_anim_{seq}_*.png'))
                   if re.fullmatch(r'\d+', os.path.basename(f)[len(f'readme_anim_{seq}_'):-4]))[first:first + count]
    return [scaled(crop(Image.open(f).convert('RGB'), box), width) for f in files]


def gif(frames, out, fps):
    # one palette for all frames from a sample of them; index 255 = transparent (pixel as in the frame before)
    sample = Image.new('RGB', (frames[0].width, frames[0].height * 4))
    for i, k in enumerate(np.linspace(0, len(frames) - 1, 4).astype(int)):
        sample.paste(frames[k], (0, i * frames[0].height))
    pal_img = sample.quantize(255, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    idx = [np.asarray(f.quantize(palette=pal_img, dither=Image.Dither.NONE)) for f in frames]
    palette = pal_img.getpalette()[:255 * 3] + [0, 0, 0]
    out_frames = []
    prev = None
    for a in idx:
        b = a.copy()
        if prev is not None:
            b[a == prev] = 255
        prev = a
        im = Image.fromarray(b.astype(np.uint8), 'P')
        im.putpalette(palette)
        out_frames.append(im)
    out_frames[0].save(out, save_all=True, append_images=out_frames[1:], duration=round(1000 / fps), loop=0,
                       transparency=255, disposal=1, optimize=False)
    print(f'{out}: {len(frames)} frames, {os.path.getsize(out) // 1024} KB')


def anims():
    for seq, (name, box, width, fps, first, count) in ANIMS.items():
        frames = frames_of(seq, box, width, first, count)
        if len(frames) < 10:
            continue
        out = os.path.join(DST, name + '.gif')
        gif(frames, out, fps)
        w = width
        while os.path.getsize(out) > MAX_BYTES:
            w = int(w * 0.95) // 2 * 2
            print(f'{out}: over {MAX_BYTES // 1000} KB, again at width {w}')
            gif(frames_of(seq, box, w, first, count), out, fps)


def unlinked():
    """M76 (U19): the files of docs/images that no page links (README, FEATURES, the mod page, the Modrinth gallery): every
    still is made with and without shaders, the pages pick one; commit only what they use."""
    pages = ''
    for p in ('README.md', 'FEATURES.md', 'docs/description.md', 'docs/modrinth-gallery.json'):
        if os.path.exists(p):
            with open(p, encoding='utf-8') as fh:
                pages += fh.read()
    loose = sorted(f for f in os.listdir(DST) if f not in pages)
    if loose:
        print(f'not linked by any page (delete them or link them): {len(loose)}')
        for f in loose:
            print('  ' + os.path.join(DST, f))


if __name__ == '__main__':
    os.makedirs(DST, exist_ok=True)
    stills()
    menus()
    gui()
    anims()
    unlinked()
