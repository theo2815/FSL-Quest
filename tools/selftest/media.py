"""Self-test for sign media path validation and disk cross-check (S3-00a; F-411).
Usage: python -X utf8 tools/selftest/media.py

Copies tools/, shared/content/, and shared/media/ into a temporary root (because tools/size.py
resolves ROOT from __file__) and proves:
  1. The unchanged repo passes both tools/size.py and tools/content.py.
  2. A planted sign JSON referencing a missing media file ("media/alphabet/missing.webp")
     causes tools/size.py to print RESULT FAIL and FAIL shared/content/signs/...
  3. Planted traversal / double-slash / backslash / trailing-newline media paths cause
     tools/content.py to print RESULT FAIL.
Prints PASS/FAIL lines and ends with RESULT PASS or RESULT FAIL.
"""
import json, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def run(cmd, cwd):
    p = subprocess.run([sys.executable, '-X', 'utf8', *cmd], cwd=cwd, capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def copy_fixture(tmp):
    shutil.copytree(ROOT / 'tools', tmp / 'tools', ignore=shutil.ignore_patterns('__pycache__'))
    shutil.copytree(ROOT / 'shared' / 'content', tmp / 'shared' / 'content')
    shutil.copytree(ROOT / 'shared' / 'media', tmp / 'shared' / 'media')
    shutil.copytree(ROOT / 'shared' / 'models', tmp / 'shared' / 'models')  # size.py checks its list too (S3-15a)
    for app in ('web', 'android'):  # content.py checks each app's own camera list too (S3-31aw, S3-31a)
        (tmp / app).mkdir(parents=True, exist_ok=True)
        shutil.copy2(ROOT / app / 'camera-list.json', tmp / app / 'camera-list.json')


def plant_sign_media(tmp, field, value):
    sign_path = tmp / 'shared' / 'content' / 'signs' / 'sign-a.json'
    data = json.loads(sign_path.read_text('utf-8'))
    data['media'] = {field: value}
    sign_path.write_text(json.dumps(data, indent=2) + '\n', 'utf-8')


def main():
    fails = []

    def expect(name, ok, detail=''):
        print(('%s %s' % ('PASS' if ok else 'FAIL', name)) + (': ' + detail if detail and not ok else ''))
        if not ok:
            fails.append(name)

    with tempfile.TemporaryDirectory() as td:
        base = Path(td)

        # 1. Clean copy passes both size.py and content.py
        clean = base / 'clean'
        copy_fixture(clean)
        rc, out = run(['tools/size.py'], clean)
        expect('clean size.py passes', rc == 0 and 'RESULT PASS' in out, out.strip())
        rc, out = run(['tools/content.py', 'shared/content'], clean)
        expect('clean content.py passes', rc == 0 and 'RESULT PASS' in out, out.strip())

        # 1b. Planted valid photo + quizPhoto passes both content.py and size.py
        valid = base / 'valid'
        copy_fixture(valid)
        sign_path = valid / 'shared' / 'content' / 'signs' / 'sign-a.json'
        sign_data = json.loads(sign_path.read_text('utf-8'))
        sign_data['media'] = {'photo': 'media/alphabet/a.webp', 'quizPhoto': 'media/alphabet/a-quiz.webp'}
        sign_path.write_text(json.dumps(sign_data, indent=2) + '\n', 'utf-8')
        rc, out = run(['tools/content.py', 'shared/content'], valid)
        expect('valid media photo/quizPhoto passes content.py', rc == 0 and 'RESULT PASS' in out, out.strip())
        rc, out = run(['tools/size.py'], valid)
        expect('valid media photo/quizPhoto passes size.py', rc == 0 and 'RESULT PASS' in out, out.strip())

        # 2. Planted missing quizPhoto fails size.py with FAIL shared/content/signs/sign-a.json
        missing = base / 'missing'
        copy_fixture(missing)
        plant_sign_media(missing, 'quizPhoto', 'media/alphabet/missing.webp')
        rc, out = run(['tools/size.py'], missing)
        expect(
            'missing media.quizPhoto fails size.py',
            rc != 0 and 'RESULT FAIL' in out and 'FAIL shared/content/signs/sign-a.json' in out,
            out.strip(),
        )

        # 3. Planted bad media paths fail content.py schema regex
        for label, bad_path in [
            ('parent traversal ..', 'media/../secret.webp'),
            ('double slash //', 'media/alphabet//a.webp'),
            ('backslash \\', 'media/alphabet\\a.webp'),
            ('trailing newline', 'media/alphabet/a.webp\n'),
        ]:
            bad_dir = base / ('bad_' + label.split()[0])
            copy_fixture(bad_dir)
            plant_sign_media(bad_dir, 'photo', bad_path)
            rc, out = run(['tools/content.py', 'shared/content'], bad_dir)
            expect(
                'bad path (%s) fails content.py' % label,
                rc != 0 and 'RESULT FAIL' in out,
                out.strip(),
            )

    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
