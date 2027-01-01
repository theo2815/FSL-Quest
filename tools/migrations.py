"""Check the database migrations (S4-09, NFR-52). Usage: python -X utf8 tools/migrations.py supabase/migrations [--base-ref origin/main]

Every *.sql file is named <14 digits>_<snake_case>.sql and no two share a timestamp. A migration that is on main is never
edited or removed, and a new one is newer than every migration on main. With no such ref here, or outside a git repo, only
the names are checked, and an INFO line says so. Prints FAIL per finding, then RESULT PASS or RESULT FAIL.
"""
import argparse, re, subprocess, sys
from pathlib import Path

NAME = re.compile(r'(\d{14})_[a-z0-9_]+\.sql')


def git(folder, *args):
    return subprocess.run(['git', '-C', str(folder), *args], check=True, capture_output=True, text=True, encoding='utf-8').stdout


def fork(folder, ref):
    """The commit where this branch left ref, so that what was merged to ref since is not taken for a change made here.
    None when ref is not here; ref itself when the two share no history."""
    try:
        git(folder, 'rev-parse', '--verify', '--quiet', ref + '^{commit}')
    except subprocess.CalledProcessError:
        return None
    try:
        return git(folder, 'merge-base', ref, 'HEAD').strip()
    except subprocess.CalledProcessError:
        return ref


def names_at(folder, commit, suffix):
    return {n for n in git(folder, 'ls-tree', '--name-only', commit).splitlines() if n.endswith(suffix)}


def problems(folder, ref):
    """(the findings, the INFO line)"""
    names = sorted(p.name for p in folder.glob('*.sql'))
    fails, seen = [] if names else ['no *.sql migrations in %s' % folder], {}
    for name in names:
        m = NAME.fullmatch(name)
        if not m:
            fails.append('%s is not named <14 digits>_<snake_case>.sql' % name)
        elif m[1] in seen:
            fails.append('%s has the timestamp of %s' % (name, seen[m[1]]))
        else:
            seen[m[1]] = name
    base = fork(folder, ref)
    if base is None:
        return fails, 'no %s here: migrations on main were not compared' % ref
    applied, merged = names_at(folder, base, '.sql'), names_at(folder, ref, '.sql')
    # git diff, not the bytes on disk: a Windows checkout has other line ends than the commit
    for name in git(folder, 'diff', '--name-only', '--no-renames', '--relative', base, '--', '.').splitlines():
        if name in applied:
            fails.append('%s is on %s and was changed or removed: write a new migration instead' % (name, ref))
    newest = max(merged, default='')
    for name in names:
        if name not in applied | merged and name[:14] <= newest[:14]:
            fails.append('%s is not newer than %s, the newest on %s: give it a new timestamp' % (name, newest, ref))
    return fails, 'compared with %s: %d migrations there, %d here' % (ref, len(merged), len(names))


def main():
    p = argparse.ArgumentParser()
    p.add_argument('migrations', type=Path)
    p.add_argument('--base-ref', default='origin/main')
    a = p.parse_args()
    fails, info = problems(a.migrations, a.base_ref)
    for line in fails:
        print('FAIL ' + line)
    print('INFO ' + info)
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
