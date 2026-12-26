"""Check the GitHub workflow files (S2-33, F-017). Usage: python -X utf8 tools/workflows.py <workflows folder>

R1 every `uses:` is owner/repo@<40 hex characters> or a local ./ action.
R2 deploy.yml is started only by workflow_run of checks, completed, on main: no other trigger.
R3 CLOUDFLARE_API_TOKEN appears only in deploy.yml, and only in a job that has `environment:`.
R4 every workflow has a top-level `permissions:`, and none says write-all or gives any scope write.
R5 the deploy job's `if:` is exactly a successful checks run of a push to main and the switch vars.PAGES_DEPLOY.
R6 no `run:` line reads a branch name or a commit message (text anyone can type must not reach a shell), and no
   plain `run:` value holds ": " (that is not valid YAML, and GitHub would not load the file).
R7 any `secrets` reference (`secrets.NAME`, `secrets['NAME']`, `${{ toJSON(secrets) }}`, case-insensitive) appears only in deploy.yml, and only in a job that has `environment:`.
R8 any workflow whose `on:` block has a `push:` trigger must filter it with `branches:` and must have no `tags:` or `tags-ignore:` filter.
R9 any `run:` command invoking `npm ci` / `npm install` / `npm i` must include `--ignore-scripts` in that command segment and never re-enable scripts.
R10 checks.yml's all-jobs pattern names ml/ and supabase/, so a change there runs every job (F-259, F-435).
R11 deploy.yml: an older deploy never cancels or replaces a newer one. The whole workflow is one queue in which every
   run waits (`queue: max`) and no job has a queue of its own; the step right before the deploy step compares the
   commit on the site with this one, on the whole history, and the deploy step and the job after it run only when that
   step says so. wrangler is used nowhere else.
R2, R5, R8 and R11 leave comments out before they match; R7 and R9 also inspect shell strings inside `run:`. tools/selftest/run.py plants a mistake for each rule.
Prints FAIL lines, then RESULT PASS or RESULT FAIL.
"""
import re, sys
from pathlib import Path

# shortcut: lines are matched as text, use a YAML reader if a rule needs structure
TOKEN = 'CLOUDFLARE_API_TOKEN'
PINNED = re.compile(r'[\w.-]+/[\w./-]+@[0-9a-f]{40}')
TRIGGER = ['workflow_run:', 'workflows: [checks]', 'types: [completed]', 'branches: [main]']
DEPLOY_IF = ["github.event.workflow_run.conclusion == 'success'", "github.event.workflow_run.head_branch == 'main'",
             "github.event.workflow_run.event == 'push'", "vars.PAGES_DEPLOY == 'on'"]
QUEUE = ['group: deploy', 'queue: max']
DEPLOYER = 'uses: cloudflare/wrangler-action@'
DEPLOY_STEP_IF = "if: steps.order.outputs.deploy == 'yes'"
DEPLOYED = 'deployed: ${{ steps.order.outputs.deploy }}'
VERIFY_IF = "if: needs.deploy.outputs.deployed == 'yes'"
ORDER = [  # the whole step `order`, word for word; tools/selftest/run.py runs its script
    'name: Is the site already on a newer commit?',
    'id: order',
    'env:',
    'SITE: ${{ vars.DEPLOY_URL }}',
    'run: |',
    'mine=$(git rev-parse HEAD)',
    'live=$(curl -fsS --retry 3 --max-time 30 "$SITE/commit.txt" -o "$RUNNER_TEMP/live" && head -n 1 "$RUNNER_TEMP/live")',
    'if [[ "$live" =~ ^[0-9a-f]{40}$ ]] && [ "$live" != "$mine" ]; then',
    'git cat-file -e "$live^{commit}" || { echo "::error::The site is on commit $live, which is not in the history: nothing was changed."; exit 1; }',
    'if git merge-base --is-ancestor "$mine" "$live"; then',
    'echo "::notice::Skipped, the site was not changed: it is already on the newer commit $live, and this run is for $mine."',
    'exit 0',
    'fi',
    'fi',
    'echo "$mine" > web/build/commit.txt',
    'echo "deploy=yes" >> "$GITHUB_OUTPUT"',
    'echo "::notice::This run puts commit $mine on the site."',
]
NOT_IN_RUN = ['github.event.workflow_run.head_branch', 'head_commit', 'display_title', 'github.head_ref']
WIDE = re.compile(r'''write-all|[\w-]+:\s*['"]?write(?![\w-])['"]?''')
SECRET_REF = re.compile(r'''\bsecrets\s*(?:\.\s*([A-Za-z_]\w*)|\[\s*['"]([^'"]+)['"]\s*\])''', re.I)
SECRET_BARE = re.compile(r'\bsecrets\b', re.I)
NPM_INSTALL = re.compile(r'(?:^|\s)npm\b.*?(?:^|\s)(ci|install|i)(?:\s|$)')
IGNORE_SCRIPTS = re.compile(r'(?:^|\s)--ignore-scripts(?:\s|$)')
UNIGNORE_SCRIPTS = re.compile(
    r'--ignore-scripts\s*=\s*false|--no-ignore-scripts|--foreground-scripts|\bnpm_config_ignore_scripts\s*=\s*false', re.I
)


def yaml_key(line):
    """Unquoted YAML mapping key at the start of a line (optional list dash), or None."""
    m = re.match(r'''^\s*(?:-\s+)?(['"]?)([\w-]+)\1\s*:''', code(line))
    return m[2] if m else None


def code(line):
    """The line without its comment."""
    return re.sub(r'(^|\s)#.*', '', line).rstrip()


def column(line):
    """Where the key of the line starts: a list item's dash does not count."""
    return len(line) - len(line.lstrip(' -'))


def value(lines, i):
    """Line numbers (from 0) of the key on line i and of the lines under it, which sit deeper."""
    out = [i]
    for j in range(i + 1, len(lines)):
        if lines[j].strip() and not lines[j].lstrip().startswith('#') and column(lines[j]) <= column(lines[i]):
            break
        out.append(j)
    return out


def jobs(lines):
    """{job name: its line numbers}, from the two-space keys under the top-level jobs:."""
    found, start = {}, next((i for i, l in enumerate(lines) if l.startswith('jobs:')), None)
    if start is None:
        return found
    for i in value(lines, start)[1:]:
        m = re.match(r'''  (['"]?)([\w-]+)\1:\s*$''', code(lines[i]))
        if m:
            found[m[2]] = value(lines, i)
    return found


def steps(lines, rows):
    """The steps of a job (its line numbers), each as its lines without comments, indents and dashes."""
    out = []
    for i in rows:
        if re.match(r'      - ', lines[i]):
            out.append([])
        if out and code(lines[i]).strip():
            out[-1].append(code(lines[i]).strip().removeprefix('- '))
    return out


def deploy_order(lines, job_lines, fail):
    """R11: the queue of deploy.yml and the step that keeps an older commit off the site."""
    queues = [i for i, l in enumerate(lines) if yaml_key(l) == 'concurrency']
    top = next((i for i in queues if column(lines[i]) == 0), None)
    if top is None or [code(lines[i]).strip() for i in value(lines, top)[1:] if code(lines[i]).strip()] != QUEUE:
        fail(top or 0, 'the workflow\'s concurrency: is not exactly ' + ', '.join(QUEUE))
    for i in queues:
        if i != top:
            fail(i, 'a job has a concurrency: of its own')
    found = False
    for name, rows in job_lines.items():
        job = steps(lines, rows)
        for n, step in enumerate(job):
            if not any(l.startswith(DEPLOYER) for l in step):
                if any('wrangler' in l for l in step):
                    fail(rows[0], 'wrangler outside the deploy step')
                continue
            found = True
            if DEPLOY_STEP_IF not in step:
                fail(rows[0], 'the deploy step lacks the line ' + DEPLOY_STEP_IF)
            if not n or job[n - 1] != ORDER:
                fail(rows[0], 'the step before the deploy step is not the order step, word for word')
            if not any(l.startswith('uses: actions/checkout@') for l in job[0]) or 'fetch-depth: 0' not in job[0]:
                fail(rows[0], 'the deploy job does not check out the whole history (fetch-depth: 0)')
            if DEPLOYED not in [code(lines[i]).strip() for i in rows]:
                fail(rows[0], 'the deploy job lacks the output ' + DEPLOYED)
        text = [code(lines[i]).strip() for i in rows]
        if 'needs: deploy' in text and VERIFY_IF not in text:
            fail(rows[0], 'a job after the deploy lacks the line ' + VERIFY_IF)
    if not found:
        fail(0, 'no step ' + DEPLOYER)


def check(f, lines):
    name, out = f.name, []
    fail = lambda i, what: out.append('FAIL %s:%d: %s' % (name, i + 1, what))
    job_lines = jobs(lines)
    in_env_job = lambda idx: any(
        idx in rows and any(re.match(r'''    (['"]?)environment\1:''', code(lines[j])) for j in rows)
        for rows in job_lines.values()
    )
    if not any(l.startswith('permissions:') for l in lines):
        out.append('FAIL %s: no top-level permissions:' % name)
    for i, line in enumerate(lines):
        m = re.match(r'\s*(?:-\s+)?uses:\s*([^\s#]+)', line)
        if m and not (PINNED.fullmatch(m[1]) or m[1].startswith('./')):
            fail(i, 'action not pinned to a commit: ' + m[1])
        for wide in WIDE.findall(line):
            fail(i, 'permissions too wide: ' + wide)
        if TOKEN in line:
            if name != 'deploy.yml':
                fail(i, TOKEN + ' outside deploy.yml')
            elif not in_env_job(i):
                fail(i, TOKEN + ' in a job with no environment:')
        secret_matches = list(SECRET_REF.finditer(line))
        for m in secret_matches:
            ref = 'secrets.' + (m[1] or m[2])
            if name != 'deploy.yml':
                fail(i, ref + ' outside deploy.yml')
            elif not in_env_job(i):
                fail(i, ref + ' in a job with no environment:')
        if not secret_matches and not line.lstrip().startswith('#') and SECRET_BARE.search(line):
            if name != 'deploy.yml':
                fail(i, 'secrets outside deploy.yml')
            elif not in_env_job(i):
                fail(i, 'secrets in a job with no environment:')
        if yaml_key(line) == 'run':
            if not re.match(r'''\s*(?:-\s+)?(['"]?)run\1:\s*[|>'"]''', line) and ': ' in code(line).split(':', 1)[1]:
                fail(i, 'a plain run: value holds ": ", not valid YAML')
            block = value(lines, i)
            block_unignore = any(not lines[k].lstrip().startswith('#') and UNIGNORE_SCRIPTS.search(lines[k]) for k in block)
            for j in block:
                for word in NOT_IN_RUN:
                    if word in lines[j]:
                        fail(j, 'a run: line reads ' + word)
                if lines[j].lstrip().startswith('#'):
                    continue
                for seg in re.split(r'&&|\|\||[;|&]', lines[j]):
                    nm = NPM_INSTALL.search(seg)
                    if nm and (not IGNORE_SCRIPTS.search(code(seg)) or block_unignore):
                        cmd = 'npm ci' if nm[1] == 'ci' else 'npm ' + nm[1]
                        fail(j, cmd + ' without --ignore-scripts')
    on = next((i for i, l in enumerate(lines) if column(l) == 0 and yaml_key(l) == 'on'), None)
    if on is None:
        out.append('FAIL %s: no on:' % name)
    else:
        if re.search(r'\bpush\b', code(lines[on]).split(':', 1)[1]):
            fail(on, 'push has no branches: filter')
        on_rows = [i for i in value(lines, on)[1:] if code(lines[i])]
        on_top = min((column(lines[i]) for i in on_rows), default=0)
        for i in on_rows:
            if column(lines[i]) == on_top and yaml_key(lines[i]) == 'push':
                push_rows = [j for j in value(lines, i)[1:] if code(lines[j])]
                ptop = min((column(lines[j]) for j in push_rows), default=0)
                if not any(column(lines[j]) == ptop and yaml_key(lines[j]) == 'branches' for j in push_rows):
                    fail(i, 'push has no branches: filter')
                for j in push_rows:
                    if column(lines[j]) == ptop and yaml_key(lines[j]) in ('tags', 'tags-ignore'):
                        fail(j, 'push has a tags: filter')
    if name == 'deploy.yml':
        if on is not None:
            inline = code(lines[on]).split(':', 1)[1].strip()
            if inline:
                fail(on, 'trigger not allowed: ' + inline)
            rows = [i for i in value(lines, on)[1:] if code(lines[i])]
            top = min((column(lines[i]) for i in rows), default=0)  # a trigger is a key at the first depth under on:
            for i in rows:
                k = yaml_key(lines[i])
                if column(lines[i]) == top and k and k != 'workflow_run':
                    fail(i, 'trigger not allowed: ' + k)
            text = [code(lines[i]).strip() for i in rows]
            for want in TRIGGER:
                if want not in text:
                    fail(on, 'the trigger lacks the line ' + want)
        deploy_order(lines, job_lines, fail)
        deploy = job_lines.get('deploy')
        cond = next((i for i in deploy or [] if re.match(r'    if:', lines[i])), None)
        if cond is None:
            out.append('FAIL deploy.yml: no deploy job with an if:')
        else:
            text = ' '.join(code(lines[i]).strip() for i in value(lines, cond))
            if re.sub(r'^if:\s*(>-?\s*)?', '', text) != ' && '.join(DEPLOY_IF):  # exact, so no || or ! slips in
                fail(cond, "the deploy job's if: is not exactly the four conditions joined by &&")
    if name == 'checks.yml':
        all_line = next((i for i, l in enumerate(lines) if "grep -qE '^(all$|" in code(l)), None)
        if all_line is None:
            out.append('FAIL checks.yml: no all-jobs pattern line')
        else:
            m = re.search(r"grep -qE '([^']+)'", code(lines[all_line]))
            pat = m[1] if m else ''
            if not (re.search(r'(?:^|[|(])ml/', pat) and re.search(r'(?:^|[|(])supabase/', pat)):
                fail(all_line, 'the all-jobs pattern lacks ml/ and supabase/')
    return out


def main():
    folder = Path(sys.argv[1])
    files = sorted([*folder.glob('*.yml'), *folder.glob('*.yaml')])
    out = [] if files else ['FAIL %s: no workflow files' % folder]
    if files and not (folder / 'deploy.yml').is_file():
        out.append('FAIL deploy.yml: missing')
    for f in files:
        out += check(f, f.read_text('utf-8').splitlines())
    print('\n'.join(out + ['RESULT ' + ('FAIL' if out else 'PASS')]))
    sys.exit(1 if out else 0)


if __name__ == '__main__':
    main()
