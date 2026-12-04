"""Draw Bao's approved SVG stills, faces and the swim waterline as transparent PNGs for Android (CH-11C; NFR-24, NFR-34).
Usage: python -X utf8 tools/bao_raster.py

Reads shared/animations/bao/catalog.json and writes shared/animations/bao/android/<same path>.png, drawn by headless
Microsoft Edge (or Chrome) on a transparent page: the same browser engine the website draws the SVGs with. A body is a
384 px square (96 dp at 4x), a face 128 px (the 32 dp portrait at 4x), the waterline its viewBox at 4x. Run it after the
approved art changes and commit what it writes; the art itself is never edited.
"""
import json, re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BAO = ROOT / 'shared/animations/bao'
BROWSERS = [Path(p) for p in (r'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe',
                              r'C:\Program Files\Microsoft\Edge\Application\msedge.exe',
                              r'C:\Program Files\Google\Chrome\Application\chrome.exe')]


def draw(browser, tmp, svg, out, w, h):
    page = tmp / 'page.html'
    page.write_text('<!doctype html><style>html,body{margin:0;background:transparent}img{display:block;width:%dpx;height:%dpx}'
                    '</style><img src="%s">' % (w, h, svg.as_uri()), 'utf-8')
    out.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run([str(browser), '--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1',
                    '--default-background-color=00000000', '--user-data-dir=%s' % (tmp / 'profile'),
                    '--window-size=%d,%d' % (w, h), '--screenshot=%s' % out, page.as_uri()],
                   check=True, capture_output=True)


def main():
    browser = next((b for b in BROWSERS if b.is_file()), None)
    if not browser:
        sys.exit('No Edge or Chrome found; install one or add its path to BROWSERS.')
    a = json.loads((BAO / 'catalog.json').read_text('utf-8'))['assets']
    jobs = [(rel, 384, 384) for rel in a['bodies'].values()] + [(rel, 128, 128) for rel in a['faces'].values()]
    water = a['travel']['swim']['waterline']
    _, _, vw, vh = (float(n) for n in re.search(r'viewBox="([^"]+)"', (BAO / water).read_text('utf-8')).group(1).split())
    jobs.append((water, round(vw * 4), round(vh * 4)))
    with tempfile.TemporaryDirectory() as tmp:
        for rel, w, h in jobs:
            out = BAO / 'android' / Path(rel).with_suffix('.png')
            draw(browser, Path(tmp), BAO / rel, out, w, h)
            print('%s %dx%d' % (out.relative_to(ROOT).as_posix(), w, h))


if __name__ == '__main__':
    main()
