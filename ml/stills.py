"""The 24 still letters of a version 3 checker: what its net learns from, and its hold (SC-STILL-1; FR-41, FR-47, FR-49, NFR-10,
NFR-11). Local, offline development.

Usage: python -X utf8 ml/stills.py <manifest.json> <build folder> <signers folder>   (numpy, from ml/requirements.txt)

The net is the pick of SC-SMARTER-1, taught on both OS-2c sources and on the cleared signers of moves.py. Of a signer's letter
only the middle is taught: the times in the spans files are right to about half a second, so its ends hold the neighbour in the
alphabet. The hands of a signed Z are taught as none of the letters. NETS nets of other seeds are averaged into one, so the file
does not hang on the luck of one. Their numbers and the hold were picked on people left out (vault, the SC-STILL-1 journal).
The scale (mean and spread) stays the one of the two OS-2c sources alone, as the hand tests of J and Z are written in it.
Run as a script it writes nothing: it leaves one signer out, teaches the rest and tries that signer with judge.py. Their points
were found in every frame of a video, so this is kinder than a slow camera. build_checker.py --net writes the checker, taught on
everybody: nobody unseen is left to score that file with. Only counts are printed.
"""
import json
import math
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
import compare_field as cf  # noqa: E402
import compare_letters as cl  # noqa: E402
import compare_smarter as cs  # noqa: E402
import moves as mv  # noqa: E402
from build_checker import net_text, usable_frames  # noqa: E402
from judge import entries_of, judge, load_numbers  # noqa: E402

HOLD = {'holdMs': 700, 'forgiveMs': 400, 'minGood': 5, 'goodShare': .5, 'leadMs': 2000}
# A score of LINE passes. The file says 0.5, the lowest line its shape knows: every output's bias is raised to make them the same.
LINE = .3
NETS, NONE = 3, len(cl.A24)
CUT = {'sign-z': .1}  # the share of a span left out at each end: a fifth, but for the whole Z
TWICE = [(cl.A24.index('sign-' + asked), cl.A24.index('sign-' + signed)) for asked, signed in ('ur', 'nm', 'vk')]  # the pairs let in most


def scale(P):
    """(mean, spread) of the hands P and their variants, as written in the file."""
    X = cs.featurize(np.concatenate([P, cs.variants(P, cs.COPIES['net'], cl.SEEDS[0])]), 'both')
    return [np.array([float('%.6g' % v) for v in x]) for x in (X.mean(0), np.maximum(X.std(0), 1e-6))]


def with_signers(P, y, people, n):
    """The hands P, their letters y (places in A24), and those of the people; NONE for a hand that signs no still letter."""
    Ps, ys = [P], [y]
    for sign, frames in (x for p in people.values() for x in p.get('spans', []) if x[0] != 'sign-j' and x[1]):
        start, end = frames[0]['t'], frames[-1]['t']
        off = CUT.get(sign, .2) * (end - start)
        Ps.append(cf.hand_array(usable_frames(mv.between(frames, start + off, end - off), n)[::2]))
        ys.append(np.full(len(Ps[-1]), cl.A24.index(sign) if sign in cl.A24 else NONE))
    return np.concatenate(Ps), np.concatenate(ys)


def net(P, y, by, seed=cl.SEEDS[0]):
    """The mean of NETS nets as one net with the hidden units of all of them, its line moved from LINE to 0.5."""
    nets = [cs.train('net', 'both', True, P, y, seed=seed + 100 * i, C=NONE, scale=by, twice=TWICE) for i in range(NETS)]
    into, out, into_bias, out_bias = zip(*(m['W'] for m in nets))
    return dict(nets[0], W=[np.concatenate(into, 1), np.concatenate(out) / NETS, np.concatenate(into_bias),
                            np.mean(out_bias, 0) + math.log((1 - LINE) / LINE)])


def main(argv):
    n = load_numbers()
    P, y, _ = cl.everything(cs.load(argv[0], argv[1], n), cl.load_new(argv[0], n))
    people, by, r = mv.load_people(mv.load_moves(argv[0]), argv[2], n), scale(P), np.random.default_rng(3)
    for out, person in people.items():
        if 'spans' not in person:
            continue
        m = net(*with_signers(P, y, {w: p for w, p in people.items() if w != out}, n), by)
        entries, right, wrong = entries_of(json.loads(net_text(m, .5, cl.A24))), [], []
        for signed, frames in person['spans']:
            for fps in (9, 15):
                seen = mv.seen_at(frames, fps, r)
                for asked, entry in entries.items():
                    (right if asked == signed else wrong).append(judge(entry, seen, n)['kind'] == 'matched')
        print('without %s: right %d of %d, wrong %d of %d' % (out, sum(right), len(right), sum(wrong), len(wrong)), flush=True)
    return 0


if __name__ == '__main__':
    sys.exit(main(sys.argv[1:]))
