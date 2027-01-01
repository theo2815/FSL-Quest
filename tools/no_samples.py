"""A release build holds no sample state and no gallery (UB-05, the Android file UB-10).
Usage: python -X utf8 tools/no_samples.py web/build | android/app/build/outputs/apk/<kind>/release/app-<kind>-release-unsigned.apk [--normal] [--allow-url <url>]

Every sample file holds the string FSLQ-SAMPLE in its data and the gallery holds FSLQ-GALLERY, so either one survives
into any built file that took them in; a study-only file holds FSLQ-STUDY-ONLY and the camera stand-in holds
FSLQ-STANDIN, so a dev, normal or Android build that took either one in fails. An Android release file (.apk) is a zip
whose code is compressed, so each file inside it is read unpacked. Fails on a file that holds one, or when the build is
missing or empty (a check of nothing is no check).
--normal (S2-16, a normal build): also fails on a JSON file holding an object with "draft": true (a draft sign shipped
as a file), on the test-only login, by its mark FSLQ-TESTLOGIN (F-085, F-014) and by its own names, so leaving the mark
out hides nothing (F-306), on the local Supabase seen from the Android emulator, http://10.0.2.2 (F-344), and on the
mark of the Sign Check test page, FSLQ-TEST-PAGE, which dev and study builds hold (sign-check-test-page).
Every build (S4-07, F-324): also fails on a hosted Supabase address other than --allow-url's; with no --allow-url, or an
empty one, on any.
Prints FAIL lines, then RESULT PASS or RESULT FAIL.
"""
import argparse, json, re, sys, zipfile
from pathlib import Path
from urllib.parse import urlsplit

MARKS = [b'FSLQ-SAMPLE', b'FSLQ-GALLERY', b'FSLQ-STUDY-ONLY', b'FSLQ-STANDIN']
# Never signInWithPassword: @supabase/supabase-js holds that name itself.
NORMAL_MARKS = [b'FSLQ-TESTLOGIN', b'__fslq', b'testLogin', b'TestLogin', b'FSLQ-TEST-PAGE', b'http://10.0.2.2']
# The whole host, so x.supabase.co.example.com is never taken for x.supabase.co. https://* is a wildcard of the page policy;
# supabase-js itself holds a bare *.supabase.co. Any other scheme (wss), or none, leaves the host alone to match, and an
# address joined from pieces leaves .supabase.co.
SUPABASE_URL = re.compile(rb'(?<![a-z0-9.*-])(?:https?://[a-z0-9.*-]*|[a-z0-9.-]*)\.supabase\.co(?![a-z0-9-])(?:[a-z0-9.-]*[a-z0-9])?', re.I)


def built_files(build):
    """(name, bytes) of every file of a build folder or of an .apk."""
    if build.suffix == '.apk' and build.is_file():
        with zipfile.ZipFile(build) as z:
            return [(i.filename, z.read(i)) for i in z.infolist() if not i.is_dir()]
    files = [f for f in build.rglob('*') if f.is_file()] if build.is_dir() else []
    return [(f.relative_to(build).as_posix(), f.read_bytes()) for f in files]


def has_draft(value):
    """An object anywhere in the JSON value with "draft": true."""
    if isinstance(value, dict):
        return value.get('draft') is True or any(has_draft(v) for v in value.values())
    return isinstance(value, list) and any(has_draft(v) for v in value)


def draft_json(name, data):
    if not name.endswith('.json'):
        return False
    try:
        return has_draft(json.loads(data))
    except ValueError:
        return False  # not JSON after all: the byte marks still apply


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter, allow_abbrev=False)
    parser.add_argument('build', type=Path)
    parser.add_argument('--normal', action='store_true')
    parser.add_argument('--allow-url', default='')
    args = parser.parse_args()
    build, normal = args.build, args.normal
    url = urlsplit(args.allow_url.lower())
    allowed = {'%s://%s' % (url.scheme, url.netloc), url.netloc}
    files = built_files(build)
    bad = [] if files else ['FAIL %s: no build to check; build it first' % build]
    for name, data in files:
        bad += ['FAIL %s holds %s' % (name, m.decode()) for m in MARKS + NORMAL_MARKS * normal if m in data]
        if normal and draft_json(name, data):
            bad.append('FAIL %s holds "draft": true in a normal build' % name)
        bad += ['FAIL %s holds disallowed Supabase address %s' % (name, url)
                for url in sorted({u.decode().lower() for u in SUPABASE_URL.findall(data)}) if url not in allowed]
    print('\n'.join(bad + ['INFO %d files checked' % len(files)]))
    print('RESULT ' + ('FAIL' if bad else 'PASS'))
    sys.exit(1 if bad else 0)


if __name__ == '__main__':
    main()
