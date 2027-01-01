"""Only allowed libraries, exact pins, and Edge function imports (UB-04 website, UB-09 Android, S4-06).
Usage: python -X utf8 tools/deps.py web/package.json tools/deps-allowed.json
       python -X utf8 tools/deps.py android/gradle/libs.versions.toml tools/deps-allowed.json
       python -X utf8 tools/deps.py supabase/functions tools/deps-allowed.json

Website: fails on a library in package.json (any dependency list) that is not in the "web" list of deps-allowed.json,
  and on any library in pinned.web whose version is not an exact x.y.z(-label).
Android: fails on a library (group:name) or a plugin (its id) in the version list that is not in the "android" list,
  and on any entry in pinned.android whose version is not an exact x.y.z(-label). When gradle/verification-metadata.xml
  sits beside the version list, also fails on any resolved library on BANNED (a data sender).
  A library typed straight into a build file, outside the version list, is stopped by tools/android_walls.py.
Functions: given a folder, reads every *.ts, *.tsx, *.js, *.mjs file and deno.json/import_map.json in each sub-folder.
  Non-relative, non-node: imports must be listed in "functions", npm:/jsr: imports need an exact @x.y.z version, and
  any sub-folder with external imports needs a deno.lock file.
Prints a FAIL line per problem, then RESULT PASS or RESULT FAIL.
"""
import json, re, sys, tomllib
import xml.etree.ElementTree as ET
from pathlib import Path

SECTIONS = ('dependencies', 'devDependencies', 'optionalDependencies', 'peerDependencies')
# a data sender must never be packed (F-248, S3 audit answer 1): the SC-2 trial's list
BANNED = [
    'com.google.android.datatransport',
    'com.google.firebase:firebase-encoders',
    'com.google.firebase:firebase-encoders-proto',
    'com.google.firebase:firebase-encoders-json',
]
# S4's libraries that can send (F-305): allowed in the build, but only :remote may take one. tools/android_walls.py holds
# this on the build files; a library that brings one along is seen when its own name is asked for on deps-allowed.json.
SENDERS = [
    'io.github.jan-tennert.supabase',
    'io.ktor',
    'com.squareup.okhttp3',
    'com.google.android.gms',
    'com.google.android.libraries.identity.googleid',
    'androidx.credentials',
]
EXACT_VER = re.compile(r'^\d+\.\d+\.\d+(-[0-9A-Za-z.]+)?$')
EXACT_SPEC = re.compile(r'^(?:npm|jsr):(?:@[^/@]+/)?[^/@]+@\d+\.\d+\.\d+(?:-[0-9A-Za-z.]+)?(?:/.*)?$')
IMPORT_RE = re.compile(r'''(?:\bfrom\s*|\bimport\s*|\b(?:import|require)\s*\(\s*)(['"`])([^'"`\n]+)\1''')
REF_RE = re.compile(r'''///\s*<reference\s+(?:types|path)\s*=\s*(['"])([^'"]+)\1''')
FN_EXTS = ('.ts', '.tsx', '.js', '.mjs', '.jsx', '.mts', '.cts', '.cjs')
REGEX_PREV_KW = {'return', 'case', 'throw', 'in', 'of', 'typeof', 'void', 'delete', 'new', 'yield', 'await', 'else', 'do'}


def lib_name(lib):
    """group:name of one library of a Gradle version list."""
    if isinstance(lib, str):  # "group:name:version"
        return ':'.join(lib.split(':')[:2])
    return lib['module'] if 'module' in lib else '%s:%s' % (lib['group'], lib['name'])


def toml_names(path):
    """group:name of every library and the id of every plugin in a Gradle version list."""
    cat = tomllib.loads(path.read_text('utf-8'))
    names = {lib_name(lib) for lib in cat.get('libraries', {}).values()}
    for plugin in cat.get('plugins', {}).values():
        names.add(plugin.split(':')[0] if isinstance(plugin, str) else plugin['id'])
    return names


def resolve_version(raw, versions):
    """Resolve a Gradle version entry (string, {ref=...}, or {strictly=...}) to its version string."""
    if isinstance(raw, dict):
        if 'ref' in raw:
            raw = versions.get(raw['ref'])
        elif set(raw) == {'strictly'}:
            raw = raw['strictly']
    if isinstance(raw, dict) and set(raw) == {'strictly'}:
        raw = raw['strictly']
    return raw


def toml_versions(path):
    """List of (name, version) for every library and plugin in a Gradle version list that declares a version."""
    cat = tomllib.loads(path.read_text('utf-8'))
    versions = cat.get('versions', {})
    found = []
    for lib in cat.get('libraries', {}).values():
        if isinstance(lib, str):
            parts = lib.split(':')
            if len(parts) >= 3 and parts[2]:
                found.append((':'.join(parts[:2]), parts[2]))
        elif 'version' in lib:
            name = lib['module'] if 'module' in lib else '%s:%s' % (lib['group'], lib['name'])
            found.append((name, resolve_version(lib['version'], versions)))
    for plugin in cat.get('plugins', {}).values():
        if isinstance(plugin, str):
            parts = plugin.split(':', 1)
            if len(parts) == 2 and parts[1]:
                found.append((parts[0], parts[1]))
        elif 'version' in plugin:
            found.append((plugin['id'], resolve_version(plugin['version'], versions)))
    return found


def resolved_names(path) -> set[str]:
    """group:name of every <component> in a Gradle verification-metadata.xml file."""
    root = ET.parse(path).getroot()
    return {'%s:%s' % (c.get('group', ''), c.get('name', ''))
            for c in root.findall('.//{*}component') if c.get('group') and c.get('name')}


FORBIDDEN_META_TAGS = ('trusted-artifacts', 'trust', 'ignored-keys', 'trusted-key', 'trusted-keys')


def verification_config_fails(path):
    """Refuse disabled verification or trust-exemption elements in verification-metadata.xml (F-248, F-284)."""
    root = ET.parse(path).getroot()
    fails = []
    vm = root.find('.//{*}verify-metadata')
    if vm is None or (vm.text or '').strip().lower() != 'true':
        fails.append('FAIL %s must set <verify-metadata>true</verify-metadata> (F-284)' % path.name)
    for tag in FORBIDDEN_META_TAGS:
        if root.find('.//{*}' + tag) is not None:
            fails.append('FAIL %s must not declare <%s>: every resolved library needs a listed sha256 (F-248, F-284)'
                         % (path.name, tag))
    return fails


def banned_match(lib, entries=BANNED):
    """Return the entry that matches group:name (exact group:name, or a group and its sub-groups), else None."""
    group = lib.split(':', 1)[0]
    for entry in entries:
        if ':' in entry:
            if lib == entry:
                return entry
        elif group == entry or group.startswith(entry + '.'):
            return entry
    return None


def strip_js_comments(text):
    """Strip // and /* */ comments while preserving string, template, and regex literals."""
    out, i, n = [], 0, len(text)
    last_tok = ''
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ''
        if c == '/' and nxt == '/':
            end = text.find('\n', i)
            i = n if end == -1 else end
            out.append(' ')
        elif c == '/' and nxt == '*':
            end = text.find('*/', i + 2)
            i = n if end == -1 else end + 2
            out.append(' ')
        elif c in ('"', "'", '`'):
            j = i + 1
            brace_depth = 0
            while j < n:
                ch = text[j]
                if ch == '\\':
                    j += 2
                elif c == '`' and brace_depth == 0 and text[j:j + 2] == '${':
                    brace_depth = 1
                    j += 2
                elif c == '`' and brace_depth > 0:
                    if ch in ('"', "'"):
                        q = ch
                        j += 1
                        while j < n:
                            if text[j] == '\\':
                                j += 2
                            elif text[j] == q:
                                j += 1
                                break
                            else:
                                j += 1
                    elif ch == '{':
                        brace_depth += 1
                        j += 1
                    elif ch == '}':
                        brace_depth -= 1
                        j += 1
                    else:
                        j += 1
                elif ch == c:
                    j += 1
                    break
                else:
                    j += 1
            out.append(text[i:j])
            last_tok = 'str'
            i = j
        elif c == '/' and (not last_tok or last_tok in '([{:;,=!?&|~^+-*%<>' or last_tok in REGEX_PREV_KW):
            j, in_cls = i + 1, False
            while j < n and text[j] != '\n':
                if text[j] == '\\':
                    j += 2
                    continue
                if text[j] == '[':
                    in_cls = True
                elif text[j] == ']':
                    in_cls = False
                elif text[j] == '/' and not in_cls:
                    j += 1
                    while j < n and text[j].isalpha():
                        j += 1
                    break
                j += 1
            out.append(' ')
            last_tok = 're'
            i = j
        elif c.isalpha() or c in '_$':
            j = i + 1
            while j < n and (text[j].isalnum() or text[j] in '_$'):
                j += 1
            word = text[i:j]
            out.append(word)
            last_tok = word
            i = j
        else:
            out.append(c)
            if not c.isspace():
                last_tok = c
            i += 1
    return ''.join(out)


def check_functions(folder, allowed_funcs):
    """Check every sub-folder (and root files/configs) of an Edge functions directory."""
    fails = []
    total_imports = 0
    folder_resolved = folder.resolve()
    subfolders = sorted(p for p in folder.iterdir() if p.is_dir() and not p.name.startswith('.'))
    all_subdirs = sorted(p for p in folder.iterdir() if p.is_dir())

    def check_spec(src_path, spec):
        nonlocal total_imports
        src = src_path.as_posix()
        if spec.startswith('node:'):
            return False
        if spec.startswith(('./', '../')):
            target = (src_path.parent / spec).resolve()
            if not target.is_relative_to(folder_resolved):
                fails.append('FAIL %s imports %s, which escapes %s' % (src, spec, folder.as_posix()))
            return False
        total_imports += 1
        if spec not in allowed_funcs:
            fails.append('FAIL %s imports %s, which is not on the functions list' % (src, spec))
        if spec.startswith(('npm:', 'jsr:')) and not EXACT_SPEC.fullmatch(spec):
            fails.append('FAIL %s imports %s with no exact version' % (src, spec))
        return True

    def check_map(cfg, seen=None):
        seen = seen if seen is not None else set()
        if not cfg.is_file():
            return 0
        rcfg = cfg.resolve()
        if rcfg in seen:
            return 0
        seen.add(rcfg)
        count = 0
        raw = cfg.read_text('utf-8')
        data = json.loads(strip_js_comments(raw) if cfg.suffix == '.jsonc' else raw)
        for val in (data.get('imports') or {}).values():
            if isinstance(val, str) and check_spec(cfg, val):
                count += 1
        for scope_map in (data.get('scopes') or {}).values():
            if isinstance(scope_map, dict):
                for val in scope_map.values():
                    if isinstance(val, str) and check_spec(cfg, val):
                        count += 1
        imap = data.get('importMap')
        if isinstance(imap, str):
            count += check_map(cfg.parent / imap, seen)
        return count

    def scan_file(f):
        count = 0
        raw = f.read_text('utf-8')
        for m in REF_RE.finditer(raw):
            if check_spec(f, m.group(2)):
                count += 1
        cleaned = strip_js_comments(raw)
        for m in IMPORT_RE.finditer(cleaned):
            if check_spec(f, m.group(2)):
                count += 1
        return count

    for nm in sorted(folder.rglob('node_modules')):
        if nm.is_dir():
            fails.append('FAIL %s: node_modules is not allowed in functions' % nm.as_posix())

    root_imports = 0
    for f in sorted(folder.iterdir()):
        if f.is_file() and f.suffix in FN_EXTS:
            root_imports += scan_file(f)
    for cfg_name in ('deno.json', 'deno.jsonc', 'import_map.json'):
        root_imports += check_map(folder / cfg_name)
    if root_imports > 0 and not (folder / 'deno.lock').is_file():
        fails.append('FAIL %s has imports and no deno.lock' % folder.as_posix())

    for sub in all_subdirs:
        if sub.name == 'node_modules':
            continue
        sub_imports = 0
        for f in sorted(sub.rglob('*')):
            if not f.is_file() or f.suffix not in FN_EXTS:
                continue
            if 'node_modules' in f.relative_to(sub).parts:
                continue
            sub_imports += scan_file(f)
        for cfg_name in ('deno.json', 'deno.jsonc', 'import_map.json'):
            sub_imports += check_map(sub / cfg_name)
        if sub_imports > 0 and not (sub / 'deno.lock').is_file():
            fails.append('FAIL %s has imports and no deno.lock' % sub.as_posix())

    return fails, total_imports, len(subfolders)


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    path = Path(sys.argv[1])
    lists = json.loads(Path(sys.argv[2]).read_text('utf-8'))
    if path.is_dir():
        fails, n_imp, n_fn = check_functions(path, set(lists.get('functions', [])))
        print('\n'.join(fails) if fails else 'PASS %d imports in %d functions, all allowed' % (n_imp, n_fn))
        print('RESULT ' + ('FAIL' if fails else 'PASS'))
        sys.exit(1 if fails else 0)
    pinned = lists.get('pinned', {})
    resolved = None
    if path.suffix == '.toml':
        names, allowed = toml_names(path), set(lists['android'])
        fails = ['FAIL %s is listed in %s but is not in %s' % (n, sys.argv[1], sys.argv[2])
                 for n in sorted(names) if n not in allowed]
        pinned_android = set(pinned.get('android', []))
        for n, v in sorted(toml_versions(path)):
            if n in pinned_android and (not isinstance(v, str) or not EXACT_VER.fullmatch(v)):
                fails.append('FAIL %s is "%s" in %s: a pinned library needs an exact version like 2.120.0' % (n, v, sys.argv[1]))
        meta = path.parent / 'verification-metadata.xml'
        if meta.is_file():
            fails.extend(verification_config_fails(meta))
            resolved = resolved_names(meta)
            for n in sorted(resolved):
                hit = banned_match(n)
                if hit is not None:
                    fails.append('FAIL %s is resolved in %s: %s is a data sender and is left out of the build'
                                 % (n, meta.name, hit))
    else:
        pkg = json.loads(path.read_text('utf-8'))
        names, allowed = {n for s in SECTIONS for n in pkg.get(s, {})}, set(lists['web'])
        fails = ['FAIL %s is listed in %s but is not in %s' % (n, sys.argv[1], sys.argv[2])
                 for n in sorted(names) if n not in allowed]
        pinned_web = set(pinned.get('web', []))
        for s in SECTIONS:
            for n, v in sorted(pkg.get(s, {}).items()):
                if n in pinned_web and (not isinstance(v, str) or not EXACT_VER.fullmatch(v)):
                    fails.append('FAIL %s is "%s" in %s: a pinned library needs an exact version like 2.120.0' % (n, v, sys.argv[1]))
    ok_line = ('PASS %d libraries, all allowed; %d resolved, none a sender' % (len(names), len(resolved))
               if resolved is not None else 'PASS %d libraries, all allowed' % len(names))
    print('\n'.join(fails) if fails else ok_line)
    print('RESULT ' + ('FAIL' if fails else 'PASS'))
    sys.exit(1 if fails else 0)


if __name__ == '__main__':
    main()
