"""Only allowed libraries (UB-04 website, UB-09 Android).
Usage: python -X utf8 tools/deps.py web/package.json tools/deps-allowed.json
       python -X utf8 tools/deps.py android/gradle/libs.versions.toml tools/deps-allowed.json

Website: fails on a library in package.json (any dependency list) that is not in the "web" list of deps-allowed.json.
Android: fails on a library (group:name) or a plugin (its id) in the version list that is not in the "android" list.
A library typed straight into a build file, outside the version list, is stopped by tools/android_walls.py.
Prints a FAIL line per library, then RESULT PASS or RESULT FAIL.
"""
import json, sys, tomllib
from pathlib import Path

SECTIONS = ('dependencies', 'devDependencies', 'optionalDependencies', 'peerDependencies')


def toml_names(path):
    """group:name of every library and the id of every plugin in a Gradle version list."""
    cat = tomllib.loads(path.read_text('utf-8'))
    names = set()
    for lib in cat.get('libraries', {}).values():
        if isinstance(lib, str):  # "group:name:version"
            names.add(':'.join(lib.split(':')[:2]))
        elif 'module' in lib:
            names.add(lib['module'])
        else:
            names.add('%s:%s' % (lib['group'], lib['name']))
    for plugin in cat.get('plugins', {}).values():
        names.add(plugin.split(':')[0] if isinstance(plugin, str) else plugin['id'])
    return names


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    path = Path(sys.argv[1])
    lists = json.loads(Path(sys.argv[2]).read_text('utf-8'))
    if path.suffix == '.toml':
        names, allowed = toml_names(path), set(lists['android'])
    else:
        pkg = json.loads(path.read_text('utf-8'))
        names, allowed = {n for s in SECTIONS for n in pkg.get(s, {})}, set(lists['web'])
    fails = ['FAIL %s is listed in %s but is not in %s' % (n, sys.argv[1], sys.argv[2]) for n in sorted(names) if n not in allowed]
    print('\n'.join(fails) if fails else 'PASS %d libraries, all allowed' % len(names))
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
