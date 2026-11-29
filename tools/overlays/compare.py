"""M69.5: compares the overlay smoke results of every overlay mod and loader, and makes contact sheets of its screenshots.

    py tools/overlays/compare.py [out_dir]            # reads run/overlays/*.tsv and run-fabric/overlays/*.tsv
    py tools/overlays/compare.py out_dir --sheets      # also one contact sheet per run (the top of every screenshot)

The smoke (runClient / runFabricClient -Psmoketestoverlays -Poverlay=jade|wthit|top) writes per run <loader>-<mod>.tsv: per target
and mode (plain / sneak) our lines (digits masked) and what the mod showed. Every mod and both loaders must say the same: the
script lists each target whose lines differ between runs, and every run's problems (<loader>-<mod>-summary.txt). Exit 1 on a
difference or a problem. A tank's list of animals is left out of the comparison (where they swim decides it).
"""
import glob
import re
import os
import sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')


ANIMAL_LINE = re.compile(r'^(♀ |♂ )?[^:]+ #%( .*)?$')


def normal(target, lines):
    """A tank's list of animals (one line each, 'Name 98%') depends on where the animals swim when the server is asked: it is
    compared as a set without them; everything else line by line."""
    if not target.startswith('tank_'):
        return lines
    return ' ¦ '.join(l for l in lines.split(' ¦ ') if not ANIMAL_LINE.match(l))


def load(path):
    rows = {}
    with open(path, encoding='utf-8') as f:
        for line in f:
            parts = line.rstrip('\n').split('\t')
            if len(parts) >= 3:
                rows[(parts[0], parts[1])] = (normal(parts[0], parts[2]), parts[3] if len(parts) > 3 else '')
    return rows


def sheets(root, out):
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        print('no PIL: no sheets')
        return
    for d in sorted(glob.glob(os.path.join(root, '*', 'screenshots', 'overlays', '*'))):
        files = sorted(glob.glob(os.path.join(d, '*.png')))
        if not files:
            continue
        cols, w = 4, 480
        cells = []
        for f in files:
            im = Image.open(f).convert('RGB')
            iw, ih = im.size
            crop = im.crop((0, 0, iw, int(ih * 0.62)))
            crop = crop.resize((w, int(crop.height * w / crop.width)))
            ImageDraw.Draw(crop).text((4, crop.height - 14), os.path.basename(f)[:-4], fill=(255, 255, 0))
            cells.append(crop)
        ch = max(c.height for c in cells)
        per = 24
        for k in range(0, len(cells), per):
            part = cells[k:k + per]
            rows = (len(part) + cols - 1) // cols
            sheet = Image.new('RGB', (cols * w, rows * ch), (0, 0, 0))
            for i, c in enumerate(part):
                sheet.paste(c, ((i % cols) * w, (i // cols) * ch))
            name = os.path.basename(d) + '_%02d.png' % (k // per)
            sheet.save(os.path.join(out, name))
            print('sheet', name)


def main():
    root = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
    out = sys.argv[1] if len(sys.argv) > 1 and not sys.argv[1].startswith('--') else os.path.join(root, 'build', 'overlays')
    os.makedirs(out, exist_ok=True)
    runs = {}
    # the run folders: run / run-fabric (1.21.1), run/<mc> / run/<mc>/fabric (the port branches)
    bases = ['run', 'run-fabric'] + sorted(os.path.relpath(d, root) for d in glob.glob(os.path.join(root, 'run', '*', 'overlays')) + glob.glob(os.path.join(root, 'run', '*', 'fabric', 'overlays')))
    bases = [b[:-len('overlays') - 1] if b.endswith('overlays') else b for b in bases]
    for base in bases:
        for path in sorted(glob.glob(os.path.join(root, base, 'overlays', '*.tsv'))):
            runs[os.path.basename(path)[:-4]] = load(path)
    report = ['runs: ' + ', '.join(runs) if runs else 'no runs found']
    bad = False
    for name in runs:
        for base in bases:
            s = os.path.join(root, base, 'overlays', name + '-summary.txt')
            if os.path.exists(s):
                with open(s, encoding='utf-8') as f:
                    lines = f.read().splitlines()
                report.append('== ' + (lines[0] if lines else name))
                report.extend('   ' + l for l in lines[1:])
                if len(lines) > 1:
                    bad = True
    keys = sorted({k for r in runs.values() for k in r})
    diff = 0
    for k in keys:
        seen = {}
        for name, r in runs.items():
            seen.setdefault(r[k][0] if k in r else '<missing>', []).append(name)
        if len(seen) > 1:
            diff += 1
            report.append('DIFF %s/%s:' % k)
            for lines, names in seen.items():
                report.append('   %s: %s' % (', '.join(names), lines))
    report.append('%d targets x modes, %d differ between the runs' % (len(keys), diff))
    if diff:
        bad = True
    with open(os.path.join(out, 'summary.txt'), 'w', encoding='utf-8') as f:
        f.write('\n'.join(report) + '\n')
    print('\n'.join(report))
    if '--sheets' in sys.argv:
        sheets(root, out)
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
