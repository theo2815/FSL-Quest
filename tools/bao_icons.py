"""Cut the website's install icons from Bao's approved art (S2-29b; F-035, FR-121).
Usage: python -X utf8 tools/bao_icons.py

Draws shared/animations/bao/mascot-front.svg centred on a square filled with --p-sand of shared/tokens/tokens.css, with
the headless Edge (or Chrome) of tools/bao_raster.py, and writes web/static/icons/: icon-192.png, icon-512.png,
icon-maskable-512.png (Bao inside the middle 60%, so a round or squircle cut keeps him whole), apple-touch-icon.png
(180 px) and favicon-32.png. Run it after the approved art changes and commit what it writes; no new art is drawn.
"""
import re, subprocess, sys, tempfile
from pathlib import Path

sys.dont_write_bytecode = True  # importing bao_raster.py must not leave tools/__pycache__ behind
from bao_raster import BROWSERS, ROOT

SVG = ROOT / 'shared/animations/bao/mascot-front.svg'
OUT = ROOT / 'web/static/icons'
# (file, side in px, share of the side Bao's height takes)
ICONS = [('icon-192.png', 192, 0.84), ('icon-512.png', 512, 0.84), ('icon-maskable-512.png', 512, 0.6),
         ('apple-touch-icon.png', 180, 0.84), ('favicon-32.png', 32, 0.94)]


def main():
    browser = next((b for b in BROWSERS if b.is_file()), None)
    if not browser:
        sys.exit('No Edge or Chrome found; install one or add its path to BROWSERS in tools/bao_raster.py.')
    sand = re.search(r'--p-sand:\s*([^;]+);', (ROOT / 'shared/tokens/tokens.css').read_text('utf-8')).group(1).strip()
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        tmp = Path(tmp)
        for name, side, share in ICONS:
            page = tmp / 'page.html'
            page.write_text('<!doctype html><style>html,body{margin:0;width:%dpx;height:%dpx;background:%s;display:grid;'
                            'place-items:center;overflow:hidden}img{height:%dpx;width:auto}</style><img src="%s">'
                            % (side, side, sand, round(side * share), SVG.as_uri()), 'utf-8')
            subprocess.run([str(browser), '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1',
                            '--user-data-dir=%s' % (tmp / 'profile'), '--window-size=%d,%d' % (side, side),
                            '--screenshot=%s' % (OUT / name), page.as_uri()], check=True, capture_output=True)
            print('%s %dx%d' % ((OUT / name).relative_to(ROOT).as_posix(), side, side))


if __name__ == '__main__':
    main()
