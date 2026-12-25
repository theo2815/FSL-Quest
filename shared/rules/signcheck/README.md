# Signcheck examples

Each file here is hand points and the answer the judge must give (the judge is plain code, tested by both apps and by ml/).
A file holds: version 1, rule "signcheck", about, hands, and examples. An example has name, input (op, sign, checker, others, frames) and expect.
A frame is t in milliseconds, light from 0 to 1, an optional aspect (the picture's width / height, above 0; 1 when absent), and hands: each with side and 21 points of x, y, z.
expect is answer (matched, not-matched or cant-see), a hint for not-matched (light, distance, slower) or a reason for cant-see (no-hand, partly-out, too-dark, too-far); or features, a list of numbers, for op "features"; or, for op "frames" (input as judge), usable and good, one boolean per frame (the judge's own per-frame marks), and passedAt, the t where the hold run first lasts holdMs, or null.
hands says whose points they are. "owner" is the owner's own hands. "synthetic" is points built by hand or by maths, never a person.
Nobody else's hand points may enter the repo (SR-17). A recording is <sign>.<take>.hands.json, hands "owner" only, and stays in ml/data/ (git-ignored).
tools/rules.py fails a file with no hands claim, with another value, or in the wrong shape. It cannot know the claim is true: the owner checks that.
The folder v3/ holds the cases of a version 3 checker (SC-SMARTER-2a), synthetic hands only. A file there has one checker, the whole version 3 file, for all its examples, so an input is op, sign (a letter of the checker) and frames.
Its ops are judge and frames as above; features, the 81 numbers of the one frame (within 1e-9, ml/features.py net_features); and scores, the score of every letter for the one frame, in the order of the checker's letters (within 1e-6, ml/judge.py net_scores).
ml/test_examples.py runs them. The website and Android tests read only the files directly in this folder until their judges read version 3 (SC-SMARTER-2b, SC-SMARTER-2c): each then adds v3/ to its own runner.
Never put a picture or a video here.
