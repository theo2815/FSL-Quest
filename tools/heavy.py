"""One heavy local check at a time on this laptop (owner, 2026-12-08). From any folder of any worktree:
python -X utf8 tools/heavy.py <command> [its arguments]     for example: ... tools/heavy.py python -X utf8 tools/verify.py shared

Two runs share one laptop: verify.py, Playwright and Gradle starve each other side by side, and two Playwright runs
clash on ports 4173 to 4175. This waits while another command holds the lock, then runs the command and exits with its
code. The lock is a file in the git folder every worktree shares, held by the system's file lock, so it is freed when
the holder ends, even when it is killed. Not on CI: a CI machine runs one job.
Self-test: python -X utf8 tools/heavy.py --selftest
"""
import os, shutil, subprocess, sys, tempfile, time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def lock_path():
    if os.environ.get('FSLQ_HEAVY_LOCK'):  # the self-test's own lock, so it never waits on a real check
        return Path(os.environ['FSLQ_HEAVY_LOCK'])
    common = subprocess.run(['git', 'rev-parse', '--git-common-dir'], cwd=ROOT, capture_output=True, text=True,
                            check=True).stdout.strip()
    return (ROOT / common).resolve() / 'fslq-heavy.lock'  # common is '.git' in the code folder, absolute in a worktree


def take(fd):
    """True when this process now holds the lock on fd. The fd is not inherited (PEP 446), so it ends with us."""
    try:
        if os.name == 'nt':
            import msvcrt
            os.lseek(fd, 0, os.SEEK_SET)
            msvcrt.locking(fd, msvcrt.LK_NBLCK, 1)
        else:
            import fcntl
            fcntl.flock(fd, fcntl.LOCK_EX | fcntl.LOCK_NB)
        return True
    except OSError:
        return False


def run(cmd):
    lock = lock_path()
    holder = lock.with_name(lock.name + '.holder')  # beside the lock: Windows refuses reads of a locked byte
    fd = os.open(lock, os.O_RDWR | os.O_CREAT)
    told = 0
    while not take(fd):
        if time.time() - told >= 60:
            try:
                who = holder.read_text('utf-8').strip()
            except OSError:
                who = 'unknown'
            print('WAIT heavy-check lock held by: ' + who, flush=True)
            told = time.time()
        time.sleep(2)
    holder.write_text('%s, since %s: %s\n' % (os.getcwd(), time.strftime('%H:%M'), ' '.join(cmd)), 'utf-8')
    tool = shutil.which(cmd[0] + '.cmd') or shutil.which(cmd[0]) or cmd[0]  # Windows has npx.cmd beside a script named npx
    return subprocess.run([tool, *cmd[1:]]).returncode


def selftest():
    results = []
    with tempfile.TemporaryDirectory() as tmp:
        env = {**os.environ, 'FSLQ_HEAVY_LOCK': str(Path(tmp) / 'lock')}
        me = [sys.executable, '-X', 'utf8', __file__]
        holder = Path(tmp) / 'lock.holder'
        # Its output goes nowhere: the sleep it starts outlives the kill below and would hold a caller's pipe open 20 s.
        first = subprocess.Popen(me + [sys.executable, '-c', 'import time; time.sleep(20)'], env=env,
                                 stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        for _ in range(100):
            if holder.exists():
                break
            time.sleep(0.2)
        second = subprocess.Popen(me + [sys.executable, '-c', 'import sys; sys.exit(3)'], env=env,
                                  stdout=subprocess.PIPE, text=True, encoding='utf-8')
        time.sleep(4)
        results.append((second.poll() is None, 'a second command waits while the first holds the lock'))
        first.kill()  # killed hard, as a tool's timeout does: the system frees the lock
        first.wait()
        try:
            out, _ = second.communicate(timeout=30)
            code = second.returncode
        except subprocess.TimeoutExpired:
            second.kill()
            out, code = '', None
        results.append(('WAIT heavy-check lock held by: ' in out and 'time.sleep(20)' in out,
                        'the waiting command says who holds the lock'))
        results.append((code == 3, 'a killed holder frees the lock; the waiting command then runs and exits with its code'))
    for ok, line in results:
        print(('PASS ' if ok else 'FAIL ') + line)
    ok = all(r[0] for r in results)
    print('RESULT ' + ('PASS' if ok else 'FAIL'))
    sys.exit(0 if ok else 1)


def main():
    if sys.argv[1:] == ['--selftest']:
        selftest()
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    sys.exit(run(sys.argv[1:]))


if __name__ == '__main__':
    main()
