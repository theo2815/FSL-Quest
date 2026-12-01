"""Self-test of the gallery's two scripts (UB-05). Usage: python -X utf8 tools/selftest/gallery.py [--no-build]

- tools/states.py: sample files are planted in web/src/lib/features/home/ as __plant__NN.samples.ts and deleted again
  (a leftover from a killed run is deleted at the start).
- tools/no_samples.py: temporary folders, and one real release build of a feature that imports a sample
  (skipped with --no-build). The build folder is deleted afterwards, so no planted build is ever checked by mistake.
The browser checks prove themselves in web/tests/gallery.spec.ts (the good and the bad fixture).
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WEB = ROOT / 'web'
HOME = WEB / 'src/lib/features/home'


def run(tool, *args):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(ROOT / 'tools' / tool), *map(str, args)],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def sample_file(*mockups):
    rows = ''.join("\t\t{ mockup: '%s', state: {} },\n" % m for m in mockups)
    return "export const samples = {\n\tmarker: 'FSLQ-SAMPLE',\n\tlist: [\n%s\t]\n};\n" % rows


def clean():
    for f in WEB.glob('src/**/__plant__*'):
        shutil.rmtree(f) if f.is_dir() else f.unlink()


def states_cases():
    # (what, the planted files' mockup IDs, the arguments, None for a pass or the regex of the FAIL line, a regex that must also show)
    cases = [
        ('no sample yet', [], [], None, r'^INFO 0 of 168 states have a sample$'),
        ('a sample of a state that was never drawn', [['scr-99z']], [], r'^FAIL .*scr-99z.*never drawn', None),
        ('two samples for one state, in two files', [['scr-09a'], ['scr-09a']], [], r'^FAIL .*scr-09a.*two samples', None),
        ('two samples for one state, in one file', [['scr-09a', 'scr-09a']], [], r'^FAIL .*scr-09a.*two samples', None),
        ('a state of a named screen with no sample', [['scr-09a']], ['SCR-09'], r'^FAIL scr-09b has no sample', None),
        ('--all with a state missing', [], ['--all'], r'^FAIL scr-01 has no sample', None),
        ('a screen ID that does not exist', [], ['SCR-05'], r'^FAIL SCR-05 is not a screen', None),
        ('every state of a named screen', [['scr-09a', 'scr-09b']], ['SCR-09'], None, r'^INFO 2 of 168 states have a sample$'),
    ]
    results = []
    for what, files, args, fail, also in cases:
        clean()
        try:
            for i, mockups in enumerate(files):
                (HOME / ('__plant__%02d.samples.ts' % i)).write_text(sample_file(*mockups), 'utf-8')
            code, out = run('states.py', 'web', *args)
        finally:
            clean()
        ok = (code == 0 and 'RESULT PASS' in out) if fail is None else (code != 0 and re.search(fail, out, re.M) is not None)
        ok &= also is None or re.search(also, out, re.M) is not None
        results.append((ok, 'states.py %s: %s' % ('passes' if fail is None else 'prints /%s/' % fail, what)))
        if not ok:
            print(out)
    return results


def no_samples_cases(tmp, build):
    results = []
    for what, content, fail in [('a clean build', 'console.log(1)', None),
                                ('a sample in the build', "const s={marker:'FSLQ-SAMPLE'}", r'^FAIL .*FSLQ-SAMPLE'),
                                ('the gallery in the build', '<div data-gallery="FSLQ-GALLERY">', r'^FAIL .*FSLQ-GALLERY')]:
        d = tmp / what.replace(' ', '-')
        (d / '_app').mkdir(parents=True)
        (d / '_app/x.js').write_text(content, 'utf-8')
        results.append(check(what, fail, *run('no_samples.py', d)))
    results.append(check('a folder that is not there', r'^FAIL .*no build', *run('no_samples.py', tmp / 'nothing')))
    if build:
        results.append(planted_build())
    return results


def planted_build():
    """The real case: a feature imports a sample, a route shows the feature, and the release build must hold it."""
    what = 'a release build where a feature imports a sample'
    clean()
    try:
        (HOME / '__plant__Home.samples.ts').write_text(sample_file('scr-09a'), 'utf-8')
        (HOME / '__plant__Home.svelte').write_text(
            "<script lang=\"ts\">\n\timport { samples } from './__plant__Home.samples.ts';\n</script>\n\n"
            "<p>{samples.list[0].mockup}</p>\n", 'utf-8')
        route = WEB / 'src/routes/__plant__'
        route.mkdir()
        (route / '+page.svelte').write_text(
            "<script lang=\"ts\">\n\timport Home from '#lib/features/home/__plant__Home.svelte';\n</script>\n\n<Home />\n", 'utf-8')
        npm = shutil.which('npm.cmd') or shutil.which('npm')
        p = subprocess.run([npm, 'run', 'build'], cwd=WEB, capture_output=True, text=True, encoding='utf-8')
        if p.returncode != 0:
            print(p.stdout[-2000:] + p.stderr[-2000:])
            return False, '%s: the planted build did not build' % what
        return check(what, r'^FAIL .*FSLQ-SAMPLE', *run('no_samples.py', WEB / 'build'))
    finally:
        clean()
        shutil.rmtree(WEB / 'build', ignore_errors=True)


def check(what, fail, code, out):
    ok = (code == 0 and 'RESULT PASS' in out) if fail is None else (code != 0 and re.search(fail, out, re.M) is not None)
    if not ok:
        print(out)
    return ok, 'no_samples.py %s: %s' % ('passes' if fail is None else 'prints /%s/' % fail, what)


def main():
    with tempfile.TemporaryDirectory() as tmp:
        results = states_cases() + no_samples_cases(Path(tmp), '--no-build' not in sys.argv)
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
