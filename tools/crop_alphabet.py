"""Crop the 5x6 stand-in FSL alphabet chart into 52 lossless WebP assets (S3-00a; F-409).
Usage:
  python -X utf8 tools/crop_alphabet.py --source <path/to/alphabet-chart-source.jpg>
         [--out shared/media/alphabet] [--review-out review/s3-00a]

Dev-only helper (uses Pillow/PIL; never imported by CI or shipped apps).
Writes <a>.webp (keeps printed letter, for Learn/Sign Check demo) and <a>-quiz.webp
(erases bottom-left printed letter via connected-component filtering, for Quizzes)
for a..z, plus a visual contact sheet and crop report under --review-out.
"""
import argparse
from collections import deque
from pathlib import Path
from PIL import Image, ImageDraw

COLS, ROWS = 5, 6
LETTERS = [chr(ord('a') + i) for i in range(26)]
PAD_X, PAD_Y = 2, 3
DARK_GRID = 160
DARK_INK = 175
HALO_INK = 250


def find_grid_lines(gray, axis, expected):
    """Return `expected` line-center coordinates along axis ('x' for vertical, 'y' for horizontal)."""
    w, h = gray.size
    px = gray.load()
    if axis == 'x':
        scores = [sum(1 for y in range(h) if px[x, y] < DARK_GRID) / h for x in range(w)]
    else:
        scores = [sum(1 for x in range(w) if px[x, y] < DARK_GRID) / w for y in range(h)]
    # Group contiguous dark runs that span >45% of the image.
    runs = []
    start = None
    for i, s in enumerate(scores):
        if s > 0.45:
            if start is None:
                start = i
        elif start is not None:
            runs.append((start, i - 1))
            start = None
    if start is not None:
        runs.append((start, len(scores) - 1))
    if len(runs) != expected:
        raise RuntimeError('expected %d %s-grid lines, found %d: %r' % (expected, axis, len(runs), runs))
    return runs


def local_h_edge(gray, x0, x1, approx_y, search=5):
    """Find the dark horizontal grid line y-span within [x0, x1] near approx_y to handle +/-1.5px tilt."""
    _, h = gray.size
    px = gray.load()
    lo, hi = max(0, approx_y - search), min(h - 1, approx_y + search)
    span = max(1, x1 - x0)
    dark_ys = [y for y in range(lo, hi + 1) if sum(1 for x in range(x0, x1) if px[x, y] < DARK_GRID) / span > 0.5]
    if not dark_ys:
        return approx_y, approx_y
    return min(dark_ys), max(dark_ys)


def local_v_edge(gray, y0, y1, approx_x, search=5):
    """Find the dark vertical grid line x-span within [y0, y1] near approx_x."""
    w, _ = gray.size
    px = gray.load()
    lo, hi = max(0, approx_x - search), min(w - 1, approx_x + search)
    span = max(1, y1 - y0)
    dark_xs = [x for x in range(lo, hi + 1) if sum(1 for y in range(y0, y1) if px[x, y] < DARK_GRID) / span > 0.5]
    if not dark_xs:
        return approx_x, approx_x
    return min(dark_xs), max(dark_xs)


def components(gray, thresh):
    """8-connected components of pixels with value < thresh."""
    w, h = gray.size
    px = gray.load()
    seen = [[False] * w for _ in range(h)]
    comps = []
    for y in range(h):
        for x in range(w):
            if px[x, y] < thresh and not seen[y][x]:
                q = deque([(x, y)])
                seen[y][x] = True
                pts = []
                min_x = max_x = x
                min_y = max_y = y
                while q:
                    cx, cy = q.popleft()
                    pts.append((cx, cy))
                    if cx < min_x:
                        min_x = cx
                    if cx > max_x:
                        max_x = cx
                    if cy < min_y:
                        min_y = cy
                    if cy > max_y:
                        max_y = cy
                    for dy in (-1, 0, 1):
                        ny = cy + dy
                        if ny < 0 or ny >= h:
                            continue
                        for dx in (-1, 0, 1):
                            nx = cx + dx
                            if 0 <= nx < w and not seen[ny][nx] and px[nx, ny] < thresh:
                                seen[ny][nx] = True
                                q.append((nx, ny))
                comps.append({
                    'pts': pts,
                    'bbox': (min_x, min_y, max_x, max_y),
                    'w': max_x - min_x + 1,
                    'h': max_y - min_y + 1,
                    'area': len(pts),
                })
    return comps


def erase_bottom_left_letter(cell_rgb):
    """Erase the printed bottom-left letter via connected-component filtering.
    Returns (quiz_rgb, stats_dict).
    """
    gray = cell_rgb.convert('L')
    w, h = gray.size
    comps = components(gray, DARK_INK)

    # Bottom-left letter box: sits in x <= 34, y >= h - 30, compact (w <= 22, h <= 22, area <= 220).
    letter_comps = []
    other_comps = []
    for c in comps:
        x0, y0, x1, y1 = c['bbox']
        is_letter = (x0 >= 2 and x1 <= 34 and y0 >= h - 30 and y1 <= h - 2 and c['w'] <= 22 and c['h'] <= 22 and c['area'] <= 220)
        if is_letter:
            letter_comps.append(c)
        else:
            other_comps.append(c)

    if not letter_comps:
        raise RuntimeError('no bottom-left letter component found in cell (%dx%d)' % (w, h))

    # Measure minimum Euclidean distance from any erased pixel to any kept dark pixel.
    letter_set = {pt for c in letter_comps for pt in c['pts']}
    other_set = {pt for c in other_comps for pt in c['pts']}

    # Also erase immediate 2px JPEG halo pixels around letter_set that stay >=2px away from other_set.
    halo_set = set()
    px_g = gray.load()
    for lx, ly in letter_set:
        for dy in range(-2, 3):
            for dx in range(-2, 3):
                nx, ny = lx + dx, ly + dy
                if 0 <= nx < w and 0 <= ny < h and (nx, ny) not in letter_set and (nx, ny) not in other_set:
                    if px_g[nx, ny] < HALO_INK:
                        near_other = any((nx + ox, ny + oy) in other_set for oy in range(-2, 3) for ox in range(-2, 3))
                        if not near_other:
                            halo_set.add((nx, ny))

    erased = letter_set | halo_set
    hand_hits = len(erased & other_set)

    min_dist_sq = None
    for lx, ly in letter_set:
        for ox, oy in other_set:
            d2 = (lx - ox) ** 2 + (ly - oy) ** 2
            if min_dist_sq is None or d2 < min_dist_sq:
                min_dist_sq = d2

    out = cell_rgb.copy()
    out_px = out.load()
    for ex, ey in erased:
        out_px[ex, ey] = (255, 255, 255)

    xs = [p[0] for p in letter_set]
    ys = [p[1] for p in letter_set]
    return out, {
        'components': len(letter_comps),
        'letter_px': len(letter_set),
        'halo_px': len(halo_set),
        'bbox': (min(xs), min(ys), max(xs), max(ys)),
        'min_hand_dist': round(min_dist_sq ** 0.5, 2) if min_dist_sq is not None else -1.0,
        'hand_hits': hand_hits,
    }


def make_contact_sheet(pairs, out_path):
    """Save a side-by-side contact sheet of (letter, learn_img, quiz_img) for visual inspection."""
    cell_w = max(max(a.width, b.width) for _, a, b in pairs)
    cell_h = max(max(a.height, b.height) for _, a, b in pairs)
    pad = 8
    label_h = 16
    pair_w = cell_w * 2 + pad
    cols = 4
    rows = (len(pairs) + cols - 1) // cols
    sheet_w = cols * (pair_w + pad) + pad
    sheet_h = rows * (cell_h + label_h + pad) + pad
    sheet = Image.new('RGB', (sheet_w, sheet_h), (235, 235, 235))
    draw = ImageDraw.Draw(sheet)
    for idx, (letter, learn_im, quiz_im) in enumerate(pairs):
        r, c = divmod(idx, cols)
        x = pad + c * (pair_w + pad)
        y = pad + r * (cell_h + label_h + pad)
        draw.text((x, y), '%s: learn | quiz' % letter.upper(), fill=(30, 30, 30))
        sheet.paste(learn_im, (x, y + label_h))
        sheet.paste(quiz_im, (x + cell_w + pad // 2, y + label_h))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path)


def main():
    ap = argparse.ArgumentParser(description='Crop FSL alphabet chart into 52 lossless WebP stand-in assets.')
    ap.add_argument('--source', required=True, help='Path to alphabet-chart-source.jpg')
    ap.add_argument('--out', default='shared/media/alphabet', help='Output directory for 52 .webp files')
    ap.add_argument('--review-out', default='review/s3-00a', help='Output directory for contact sheet and crop report')
    args = ap.parse_args()

    src_path = Path(args.source)
    if not src_path.is_file():
        raise SystemExit('source image not found: %s' % src_path)

    im = Image.open(src_path).convert('RGB')
    gray = im.convert('L')
    v_runs = find_grid_lines(gray, 'x', COLS + 1)
    h_runs = find_grid_lines(gray, 'y', ROWS + 1)

    out_dir = Path(args.out)
    out_dir.mkdir(parents=True, exist_ok=True)
    review_dir = Path(args.review_out)
    review_dir.mkdir(parents=True, exist_ok=True)

    pairs = []
    report_lines = [
        'Source: %s (%dx%d)' % (src_path.name, im.width, im.height),
        'Grid v_runs: %r' % (v_runs,),
        'Grid h_runs: %r' % (h_runs,),
        'Padding: pad_x=%d, pad_y=%d' % (PAD_X, PAD_Y),
        '',
        'letter  size      bbox_in_cell       comps  letter_px  halo_px  min_dist  hand_hits  learn_B  quiz_B',
    ]

    total_hits = 0
    for idx, letter in enumerate(LETTERS):
        r, c = divmod(idx, COLS)
        gx0 = (v_runs[c][0] + v_runs[c][1]) // 2
        gx1 = (v_runs[c + 1][0] + v_runs[c + 1][1]) // 2
        gy0 = (h_runs[r][0] + h_runs[r][1]) // 2
        gy1 = (h_runs[r + 1][0] + h_runs[r + 1][1]) // 2

        # Refine per-cell edges locally so +/-1.5px grid tilt never bleeds into the crop.
        _, top_edge = local_h_edge(gray, gx0 + 6, gx1 - 6, gy0)
        bot_edge, _ = local_h_edge(gray, gx0 + 6, gx1 - 6, gy1)
        _, left_edge = local_v_edge(gray, gy0 + 6, gy1 - 6, gx0)
        right_edge, _ = local_v_edge(gray, gy0 + 6, gy1 - 6, gx1)

        cx0 = left_edge + 1 + PAD_X
        cy0 = top_edge + 1 + PAD_Y
        cx1 = right_edge - PAD_X
        cy1 = bot_edge - PAD_Y

        learn_im = im.crop((cx0, cy0, cx1, cy1))
        quiz_im, stats = erase_bottom_left_letter(learn_im)
        total_hits += stats['hand_hits']

        learn_path = out_dir / ('%s.webp' % letter)
        quiz_path = out_dir / ('%s-quiz.webp' % letter)
        learn_im.save(learn_path, format='WEBP', lossless=True, method=6)
        quiz_im.save(quiz_path, format='WEBP', lossless=True, method=6)

        pairs.append((letter, learn_im, quiz_im))
        report_lines.append(
            '%-6s  %3dx%-3d   %-17s  %5d  %9d  %7d  %8.2f  %9d  %7d  %6d' % (
                letter, learn_im.width, learn_im.height, str(stats['bbox']),
                stats['components'], stats['letter_px'], stats['halo_px'],
                stats['min_hand_dist'], stats['hand_hits'],
                learn_path.stat().st_size, quiz_path.stat().st_size,
            )
        )

    report_lines.append('')
    report_lines.append('Total files: %d, total hand-pixel hits: %d' % (len(pairs) * 2, total_hits))
    (review_dir / 'crop-report.txt').write_text('\n'.join(report_lines) + '\n', 'utf-8')
    make_contact_sheet(pairs, review_dir / 'contact-sheet.png')

    if total_hits != 0:
        raise SystemExit('FAIL: %d hand-pixel hits detected' % total_hits)
    print('Wrote %d WebP files to %s and review files to %s (0 hand-pixel hits)' % (
        len(pairs) * 2, out_dir, review_dir))


if __name__ == '__main__':
    main()
