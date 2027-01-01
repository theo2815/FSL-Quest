"""Self-test of the gallery's two scripts (UB-05, Android parts UB-10). Usage: python -X utf8 tools/selftest/gallery.py [--no-build]

- tools/states.py: a copy of it and of tools/mockup-states.json runs in a temporary root, with sample files planted in
  its web/src/lib/features/home/ (__plant__NN.samples.ts) or android/app/src/debug/kotlin/features/home/
  (__plant__NNSamples.kt), so the real sample files never mix with the planted ones (S2-31a).
- tools/no_samples.py: temporary folders and APK files, and one real release build per app of a feature that holds a
  sample (skipped with --no-build). The build output is deleted afterwards, so no planted build is ever checked by mistake.
The browser checks prove themselves in web/tests/gallery.spec.ts (the good and the bad fixture); the Android ones in
android/app/src/test/kotlin/gallery/ (GallerySelfTest).
Prints PASS or FAIL per case, then RESULT PASS or RESULT FAIL.
"""
import json, re, shutil, subprocess, sys, tempfile, zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WEB = ROOT / 'web'
HOME = WEB / 'src/lib/features/home'
ANDROID = ROOT / 'android'
AHOME = ANDROID / 'app/src/debug/kotlin/features/home'
APK = ANDROID / 'app/build/outputs/apk/dev/release'  # S2-17: the dev release build


def run(tool, *args, root=ROOT):
    p = subprocess.run([sys.executable, '-X', 'utf8', str(root / 'tools' / tool), *map(str, args)],
                       capture_output=True, text=True, encoding='utf-8')
    return p.returncode, p.stdout + p.stderr


def sample_file(*mockups):
    rows = ''.join("\t\t{ mockup: '%s', state: {} },\n" % m for m in mockups)
    return "export const samples = {\n\tmarker: 'FSLQ-SAMPLE',\n\tlist: [\n%s\t]\n};\n" % rows


def kotlin_sample_file(*mockups):
    rows = ''.join('    Sample(mockup = "%s") { _, _ -> },\n' % m for m in mockups)
    return 'package ph.fslquest.app.features.home\n\nval plant = Samples("FSLQ-SAMPLE", listOf(\n%s))\n' % rows


# Where each app's sample files live, and how a planted one is named and written.
PLANTS = {'web': ('web/src/lib/features/home', '__plant__%02d.samples.ts', sample_file),
          'android': ('android/app/src/debug/kotlin/features/home', '__plant__%02dSamples.kt', kotlin_sample_file)}


def totals():
    """How many drawn states each app has: web every unique state, android without the website-only screens."""
    drawn = json.loads((ROOT / 'tools/mockup-states.json').read_text('utf-8'))
    count = lambda skip: len({s for screen, states in drawn.items() if screen not in skip for s in states})
    return {'web': count(()), 'android': count({'SCR-08', 'SCR-42'})}  # the WEB_ONLY of tools/states.py


def clean():
    for f in [*WEB.glob('src/**/__plant__*'), *ANDROID.glob('app/src/*/kotlin/features/**/__plant__*')]:
        shutil.rmtree(f) if f.is_dir() else f.unlink()
    for d in [AHOME]:  # a folder the plants made, left empty
        if d.is_dir() and not any(d.iterdir()):
            d.rmdir()


def states_cases(part, tmp):
    total = totals()[part]
    # (what, the planted files' mockup IDs, the arguments, None for a pass or the regex of the FAIL line, a regex that must also show)
    cases = [
        ('no sample yet', [], [], None, r'^INFO 0 of %d states have a sample$' % total),
        ('a sample of a state that was never drawn', [['scr-99z']], [], r'^FAIL .*scr-99z.*never drawn', None),
        ('two samples for one state, in two files', [['scr-09a'], ['scr-09a']], [], r'^FAIL .*scr-09a.*two samples', None),
        ('two samples for one state, in one file', [['scr-09a', 'scr-09a']], [], r'^FAIL .*scr-09a.*two samples', None),
        ('a state of a named screen with no sample', [['scr-09a']], ['SCR-09'], r'^FAIL scr-09b has no sample', None),
        ('--all with a state missing', [], ['--all'], r'^FAIL scr-01 has no sample', None),
        ('a screen ID that does not exist', [], ['SCR-05'], r'^FAIL SCR-05 is not a screen', None),
        ('every state of a named screen', [['scr-09a', 'scr-09b', 'scr-09-done']], ['SCR-09'], None, r'^INFO 3 of %d states have a sample$' % total),
    ]
    if part == 'android':  # UB-65: SCR-08 and SCR-42 are website only
        cases += [
            ('--all asks no website-only state of Android', [], ['--all'], r'^FAIL scr-01 has no sample',
             r'\A(?![\s\S]*^FAIL scr-(08|42))[\s\S]*^INFO 0 of %d states' % total),
            ('a sample of a website-only state', [['scr-08']], [], r'^FAIL scr-08: .*never drawn', None),
        ]
    folder, name, write = PLANTS[part]
    results = []
    for n, (what, files, args, fail, also) in enumerate(cases):
        root = tmp / ('states-%s-%d' % (part, n))
        (root / 'tools').mkdir(parents=True)
        for f in ['states.py', 'mockup-states.json']:
            shutil.copy2(ROOT / 'tools' / f, root / 'tools' / f)
        for f in PLANTS.values():
            (root / f[0]).mkdir(parents=True)
        for i, mockups in enumerate(files):
            (root / folder / (name % i)).write_text(write(*mockups), 'utf-8')
        code, out = run('states.py', part, *args, root=root)
        ok = (code == 0 and 'RESULT PASS' in out) if fail is None else (code != 0 and re.search(fail, out, re.M) is not None)
        ok &= also is None or re.search(also, out, re.M) is not None
        results.append((ok, 'states.py %s %s: %s' % (part, 'passes' if fail is None else 'prints /%s/' % fail, what)))
        if not ok:
            print(out)
    return results


def no_samples_cases(tmp, build):
    results = []
    for what, content, fail in [('a clean build', 'console.log(1)', None),
                                ('a sample in the build', "const s={marker:'FSLQ-SAMPLE'}", r'^FAIL .*FSLQ-SAMPLE'),
                                ('the gallery in the build', '<div data-gallery="FSLQ-GALLERY">', r'^FAIL .*FSLQ-GALLERY'),
                                ('a study-only mark in the build', "const s='FSLQ-STUDY-ONLY'", r'^FAIL .*FSLQ-STUDY-ONLY'),
                                ('a stand-in mark in the build', "const s='FSLQ-STANDIN'", r'^FAIL .*FSLQ-STANDIN')]:
        d = tmp / what.replace(' ', '-')
        (d / '_app').mkdir(parents=True)
        (d / '_app/x.js').write_text(content, 'utf-8')
        results.append(check(what, fail, *run('no_samples.py', d)))
    results.append(check('a folder that is not there', r'^FAIL .*no build', *run('no_samples.py', tmp / 'nothing')))
    # An Android release file is a zip: the code inside it is compressed, so the script must open it.
    for what, content, fail in [('a clean APK', b'dex\n035\x00Home', None),
                                ('a sample in an APK', b'dex\n035\x00FSLQ-SAMPLE', r'^FAIL .*classes\.dex holds FSLQ-SAMPLE'),
                                ('the gallery in an APK', b'dex\n035\x00FSLQ-GALLERY', r'^FAIL .*classes\.dex holds FSLQ-GALLERY'),
                                ('a study-only mark in an APK', b'dex\n035\x00FSLQ-STUDY-ONLY', r'^FAIL .*classes\.dex holds FSLQ-STUDY-ONLY'),
                                ('a stand-in mark in an APK', b'dex\n035\x00FSLQ-STANDIN', r'^FAIL .*classes\.dex holds FSLQ-STANDIN')]:
        apk = tmp / (what.replace(' ', '-') + '.apk')
        with zipfile.ZipFile(apk, 'w', zipfile.ZIP_DEFLATED) as z:
            z.writestr('classes.dex', content * 50)
        results.append(check(what, fail, *run('no_samples.py', apk)))
    results.append(check('an APK that is not there', r'^FAIL .*no build', *run('no_samples.py', tmp / 'nothing.apk')))
    # S2-16: --normal also fails on a draft sign shipped as JSON and on the test-only login mark (F-085, F-014).
    for what, rel, content, fail in [('a draft sign in a normal build', 'content/signs/sign-a.json', '{"id":"sign-a","draft":true}', r'^FAIL .*sign-a.*draft'),
                                     ('a reviewed sign in a normal build', 'content/signs/sign-a.json', '{"id":"sign-a","draft":false}', None),
                                     ('the test-only login in a normal build', '_app/x.js', "const m='FSLQ-TESTLOGIN'", r'^FAIL .*FSLQ-TESTLOGIN'),
                                     ('the Sign Check test page in a normal build', '_app/x.js', "const m='FSLQ-TEST-PAGE'", r'^FAIL .*FSLQ-TEST-PAGE'),
                                     # S4-07 (F-306): the login itself, so leaving its mark out hides nothing.
                                     ('the test-login hook name in a normal web build', '_app/x.js', 'window.__fslq={}', r'^FAIL .*__fslq'),
                                     ('the test-login function name in a normal web build', '_app/x.js', 'function testLogin(){}', r'^FAIL .*testLogin')]:
        d = tmp / ('normal-' + what.replace(' ', '-'))
        (d / rel).parent.mkdir(parents=True)
        (d / rel).write_text(content, 'utf-8')
        results.append(check(what, fail, *run('no_samples.py', d, '--normal')))
    for what, held, fail in [('the test-login name in a normal APK', b'TestLogin', r'^FAIL .*TestLogin'),
                             # S4-28 (F-345, F-344): the mark of the dev login, and the laptop's address seen from the emulator.
                             ('a normal APK holding FSLQ-TESTLOGIN', b'FSLQ-TESTLOGIN', r'^FAIL .*classes\.dex holds FSLQ-TESTLOGIN'),
                             ('a normal APK holding http://10.0.2.2', b'http://10.0.2.2', r'^FAIL .*classes\.dex holds http://10\.0\.2\.2')]:
        apk = tmp / 'normal-planted.apk'
        with zipfile.ZipFile(apk, 'w', zipfile.ZIP_DEFLATED) as z:
            z.writestr('classes.dex', (b'dex\n035\x00' + held) * 50)
        results.append(check(what, fail, *run('no_samples.py', apk, '--normal')))
    # S4-07 (F-324): a build holds no hosted Supabase address but the one allowed.
    test, real = 'https://testprojectabcdefghij.supabase.co', 'https://realprojectabcdefghij.supabase.co'
    for what, held, args, fail in [
            ('a dev build holding a disallowed Supabase address', real, ['--allow-url', test], r'^FAIL .*realprojectabcdefghij\.supabase\.co'),
            ('a dev build holding only the allowed Supabase address', test, ['--allow-url', test], None),
            ('a build holding an address, with an empty --allow-url', test, ['--allow-url', ''], r'^FAIL .*disallowed Supabase address'),
            ('an address that only starts like the allowed one', test + '.example.com', ['--allow-url', test], r'^FAIL .*disallowed Supabase address'),
            ('an address of another kind than https', real.replace('https', 'wss'), ['--allow-url', test], r'^FAIL .*disallowed Supabase address realproject'),
            ('an address put together from pieces', 'https://"+ref+".supabase.co', ['--allow-url', test], r'^FAIL .*disallowed Supabase address \.supabase\.co'),
            ('the allowed project over http', test.replace('https', 'http'), ['--allow-url', test], r'^FAIL .*disallowed Supabase address http:'),
            ('the allowed project by its host, allowed by a longer address', test.replace('https', 'wss'), ['--allow-url', test + '/rest/v1'], None),
            ('the allowed address at the end of a sentence', test + '. Next', ['--allow-url', test], None),
            ('the wildcard of a page policy', 'connect-src https://*.supabase.co', ['--allow-url', test], r'^FAIL .*disallowed Supabase address https://\*\.supabase\.co'),
            ("a wildcard in supabase-js's own words", 'a *.supabase.co host', ['--allow-url', test], None),
            ("Supabase's own website", 'https://app.supabase.com/x', [], None)]:
        d = tmp / what.replace(' ', '-')
        (d / '_app').mkdir(parents=True)
        (d / '_app/x.js').write_text('const u="%s"' % held, 'utf-8')
        results.append(check(what, fail, *run('no_samples.py', d, *args)))
    d = tmp / 'dev-with-the-test-page'
    (d / '_app').mkdir(parents=True)
    (d / '_app/x.js').write_text("const m='FSLQ-TEST-PAGE'", 'utf-8')
    results.append(check('the Sign Check test page in a dev build', None, *run('no_samples.py', d)))
    results.append(check('a normal build that is not there', r'^FAIL .*no build to check', *run('no_samples.py', tmp / 'nothing', '--normal')))
    if build:
        results += [planted_build(), *planted_android_build()]
    return results


def planted_android_build():
    """The real case on Android: a feature (main code, so in the release file) holds a sample. The same dev file holds the
    mark of the test-only login (S4-28), so its absence from a normal file means something."""
    what = 'an Android release build where a feature holds a sample'
    clean()
    try:
        (ANDROID / 'app/src/main/kotlin/features/home/__plant__HomeSamples.kt').write_text(
            'package ph.fslquest.app.features.home\n\nval plantSample = listOf("FSLQ-SAMPLE", "scr-09a")\n', 'utf-8')
        wrapper = ANDROID / ('gradlew.bat' if sys.platform == 'win32' else 'gradlew')
        p = subprocess.run([str(wrapper), '--console=plain', ':app:assembleDevRelease'], cwd=ANDROID,
                           capture_output=True, text=True, encoding='utf-8', errors='replace')
        if p.returncode != 0:
            print(p.stdout[-2000:] + p.stderr[-2000:])
            return [(False, '%s: the planted build did not build' % what)]
        apk = APK / 'app-dev-release-unsigned.apk'
        with zipfile.ZipFile(apk) as z:
            marked = any(b'FSLQ-TESTLOGIN' in z.read(n) for n in z.namelist() if n.endswith('.dex'))
        return [check(what, r'^FAIL .*classes\d*\.dex holds FSLQ-SAMPLE', *run('no_samples.py', apk)),
                (marked, 'the dev release file holds the mark FSLQ-TESTLOGIN')]
    finally:
        clean()
        shutil.rmtree(APK, ignore_errors=True)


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
        results = states_cases('web', Path(tmp)) + states_cases('android', Path(tmp)) + no_samples_cases(Path(tmp), '--no-build' not in sys.argv)
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


if __name__ == '__main__':
    main()
