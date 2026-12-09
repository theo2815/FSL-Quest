"""Check where media lives and how big the files are (L-3; NFR-12, SR-04, F-044).
Usage: python -X utf8 tools/size.py [--write-list]

Walks the code folder (not .git, node_modules, build output or review). A video, sound or photo file outside
shared/media/, or a model outside shared/models/, fails. A file over 25 MiB fails. shared/media/list.json is
{"version":1,"files":[{"path":"<under shared/media>","bytes":n,"sha256":"..."}]}: every file in that folder is in it
with the right size and hash, and every entry has its file (N-5). The files under shared/ together stay under 150 MiB
(NFR-12; SR-04's 200 MiB adds the saved progress and class work, which no source check can measure).
FSLQ_SIZE_BUDGET (bytes) sets a lower budget, for the self-test only. --write-list rewrites list.json from the folder.
Prints FAIL and INFO lines, then RESULT PASS or RESULT FAIL.
"""
import hashlib, json, os, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MEDIA_DIR = ROOT / 'shared/media'
SIGNS_DIR = ROOT / 'shared/content/signs'
LIST = MEDIA_DIR / 'list.json'
MEDIA_FIELDS = ('video', 'photo', 'quizPhoto')
SKIP = {'.git', 'node_modules', 'build', 'build-gallery', 'build-camera', '.svelte-kit', '.gradle', '.kotlin', 'review'}
MEDIA = {'.mp4', '.webm', '.mov', '.m4v', '.mp3', '.wav', '.ogg', '.jpg', '.jpeg', '.webp', '.heic', '.gif'}
MODELS = {'.task', '.tflite', '.onnx'}
# shortcut: only the file endings above count as media, add one when a new kind of media is stored
MAX_FILE = 25 * 1024 * 1024
BUDGET = 150 * 1024 * 1024


def walk():
    for top, dirs, names in os.walk(ROOT):
        if Path(top).relative_to(ROOT).parts[:1] != ('shared',):  # under shared/ every folder counts, whatever its name
            dirs[:] = [d for d in dirs if d not in SKIP]
        for name in names:
            yield Path(top) / name


def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def media_files():
    """name under shared/media: path, for every file there but the list and .gitkeep."""
    return {p.relative_to(MEDIA_DIR).as_posix(): p for p in sorted(MEDIA_DIR.rglob('*'))
            if p.is_file() and p.name not in ('list.json', '.gitkeep')}


def write_list():
    files = [{'path': name, 'bytes': p.stat().st_size, 'sha256': sha(p)} for name, p in media_files().items()]
    LIST.write_text(json.dumps({'version': 1, 'files': files}, indent=2) + '\n', 'utf-8')


def check_list():
    try:
        data = json.loads(LIST.read_text('utf-8'))
        if data['version'] != 1:
            raise ValueError('version is not 1')
        listed = {e['path']: e for e in data['files']}
    except Exception as e:  # missing, not JSON or the wrong shape: one finding, never a crash
        return ['shared/media/list.json: does not read as {"version":1,"files":[...]}: %r' % e], None
    bad, found = [], media_files()
    for name, p in found.items():
        e = listed.get(name)
        if e is None:
            bad.append('shared/media/%s: not in shared/media/list.json' % name)
        elif e.get('bytes') != p.stat().st_size:
            bad.append('shared/media/%s: size differs from the list' % name)
        elif e.get('sha256') != sha(p):
            bad.append('shared/media/%s: hash differs from the list' % name)
    bad += ['shared/media/%s: in the list, no file' % name for name in sorted(listed.keys() - found.keys())]
    return bad, set(listed.keys())


def check_sign_media(listed_paths):
    """Forward-reference check: every sign media.* path exists in shared/media/list.json."""
    if not SIGNS_DIR.is_dir():
        return []
    bad = []
    for p in sorted(SIGNS_DIR.glob('*.json')):
        try:
            data = json.loads(p.read_text('utf-8'))
        except Exception as e:
            bad.append('shared/content/signs/%s: cannot read JSON: %r' % (p.name, e))
            continue
        if not isinstance(data, dict):
            bad.append('shared/content/signs/%s: not a JSON object' % p.name)
            continue
        media = data.get('media')
        if not isinstance(media, dict):
            continue
        for field in MEDIA_FIELDS:
            val = media.get(field)
            if not isinstance(val, str):
                continue
            rel = val[len('media/'):] if val.startswith('media/') else None
            if rel is None or rel not in listed_paths:
                bad.append('shared/content/signs/%s: media.%s (%s) not in shared/media/list.json' % (p.name, field, val))
    return bad


def main():
    if sys.argv[1:] == ['--write-list']:
        write_list()
    elif sys.argv[1:]:
        sys.exit(__doc__)
    bad, shared_bytes = [], 0
    for p in walk():
        rel, size, ext = p.relative_to(ROOT).as_posix(), p.stat().st_size, p.suffix.lower()
        if ext in MEDIA and not rel.startswith('shared/media/'):
            bad.append('%s: media outside shared/media/' % rel)
        if ext in MODELS and not rel.startswith('shared/models/'):
            bad.append('%s: model outside shared/models/' % rel)
        if size > MAX_FILE:
            bad.append('%s: over 25 MiB (%d bytes)' % (rel, size))
        if rel.startswith('shared/'):
            shared_bytes += size
    list_bad, listed_paths = check_list()
    bad += list_bad
    if listed_paths is not None:
        bad += check_sign_media(listed_paths)
    budget = min(BUDGET, int(os.environ.get('FSLQ_SIZE_BUDGET') or BUDGET))
    if shared_bytes > budget:
        bad.append('shared files: %d bytes, over the 150 MiB budget%s' % (
            shared_bytes, '' if budget == BUDGET else ' (lowered to %d bytes by FSLQ_SIZE_BUDGET)' % budget))
    for b in bad:
        print('FAIL ' + b)
    print('INFO shared files: %d bytes' % shared_bytes)
    print('RESULT ' + ('FAIL' if bad else 'PASS'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
