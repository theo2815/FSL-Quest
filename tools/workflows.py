"""Check the GitHub workflow files (S2-33, F-017). Usage: python -X utf8 tools/workflows.py <workflows folder>

R1 every `uses:` is owner/repo@<40 hex characters> or a local ./ action.
R2 deploy.yml is started only by workflow_run of checks, completed, on main: no other trigger.
R3 CLOUDFLARE_API_TOKEN appears only in deploy.yml, and only in a job that has `environment:`.
R4 every workflow has a top-level `permissions:`, and none says write-all or contents: write.
R5 the deploy job's `if:` asks for a successful checks run of a push to main and the switch vars.PAGES_DEPLOY.
R6 no `run:` line reads a branch name or a commit message (text anyone can type must not reach a shell).
tools/selftest/run.py plants a mistake for each. Prints FAIL lines, then RESULT PASS or RESULT FAIL.
"""
import re, sys
from pathlib import Path

# shortcut: lines are matched as text, use a YAML reader if a rule needs structure
TOKEN = 'CLOUDFLARE_API_TOKEN'
PINNED = re.compile(r'[\w.-]+/[\w./-]+@[0-9a-f]{40}')
TRIGGER = ['workflow_run:', 'workflows: [checks]', 'types: [completed]', 'branches: [main]']
DEPLOY_IF = ["github.event.workflow_run.conclusion == 'success'", "github.event.workflow_run.head_branch == 'main'",
             "github.event.workflow_run.event == 'push'", "vars.PAGES_DEPLOY == 'on'"]
NOT_IN_RUN = ['github.event.workflow_run.head_branch', 'head_commit', 'github.head_ref']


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
        m = re.match(r'  ([\w-]+):\s*$', lines[i])
        if m:
            found[m[1]] = value(lines, i)
    return found


def check(f, lines):
    name, out = f.name, []
    fail = lambda i, what: out.append('FAIL %s:%d: %s' % (name, i + 1, what))
    job_lines = jobs(lines)
    if not any(l.startswith('permissions:') for l in lines):
        out.append('FAIL %s: no top-level permissions:' % name)
    for i, line in enumerate(lines):
        m = re.match(r'\s*(?:-\s+)?uses:\s*([^\s#]+)', line)
        if m and not (PINNED.fullmatch(m[1]) or m[1].startswith('./')):
            fail(i, 'action not pinned to a commit: ' + m[1])
        for wide in re.findall(r'write-all|contents:\s*write', line):
            fail(i, 'permissions too wide: ' + wide)
        if TOKEN in line:
            if name != 'deploy.yml':
                fail(i, TOKEN + ' outside deploy.yml')
            elif not any(i in rows and any(re.match(r'    environment:', lines[j]) for j in rows) for rows in job_lines.values()):
                fail(i, TOKEN + ' in a job with no environment:')
        if re.match(r'\s*(?:-\s+)?run:', line):
            for j in value(lines, i):
                for word in NOT_IN_RUN:
                    if word in lines[j]:
                        fail(j, 'a run: line reads ' + word)
    if name == 'deploy.yml':
        on = next((i for i, l in enumerate(lines) if l.startswith('on:')), None)
        if on is None:
            out.append('FAIL deploy.yml: no on:')
        else:
            inline = lines[on][3:].split('#')[0].strip()
            if inline:
                fail(on, 'trigger not allowed: ' + inline)
            rows = value(lines, on)
            for i in rows[1:]:
                m = re.match(r'  ([\w-]+):', lines[i])
                if m and m[1] != 'workflow_run':
                    fail(i, 'trigger not allowed: ' + m[1])
            text = '\n'.join(lines[i] for i in rows)
            for want in TRIGGER:
                if want not in text:
                    fail(on, 'the trigger lacks ' + want)
        deploy = job_lines.get('deploy')
        cond = next((i for i in deploy or [] if re.match(r'    if:', lines[i])), None)
        if cond is None:
            out.append('FAIL deploy.yml: no deploy job with an if:')
        else:
            text = ' '.join(lines[i].strip() for i in value(lines, cond))
            for want in DEPLOY_IF:
                if want not in text:
                    fail(cond, "the deploy job's if: lacks " + want)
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
