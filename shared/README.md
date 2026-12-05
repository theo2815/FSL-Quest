# shared/: what both apps use

Data only, no program code. Both apps read it at build time: nothing is copied by hand, no symbolic links. Why and how: vault `_project/architecture/code-structure.md` § 2.

| Folder | Holds |
|---|---|
| `content/` | One file per sign and per lesson with its words in three languages: `signs/`, `lessons/`, `topics/`, `cards/` (one file each, named by its ID), `camera-list.json`, and their shapes in `schemas/`. Check: `tools/content.py`. A content file's `draft` mark (a sign not reviewed yet) is not the `draft` note inside `text/` (a line not yet checked by a fluent speaker). |
| `text/` | The app's own words, one file per feature; each key keeps its three languages |
| `media/` | Sign videos and photos. Never a signer recording for training. |
| `rules/` | The rule examples both apps must pass (NFR-52). `signcheck/`: hand points as numbers, from the owner's own hands only. |
| `api/` | One example call and reply per database function; the error codes |
| `models/` | The hand tracker file and our sign checker file |
| `tokens/` | Colours, sizes, motion |
| `fonts/`, `icons/` | Each with its licence file |
| `animations/` | `bao/`: Bao's approved art, copied unchanged from the vault, and `catalog.json`, which names the body, face, motion and line each UI state uses. Check: `tools/bao_assets.py`. Bao's own lines are in `text/bao.json`. `bao/android/`: the same stills, faces and waterline as transparent PNGs for Android, drawn by headless Edge or Chrome with `python -X utf8 tools/bao_raster.py`; rerun it when the art changes and commit what it writes. |
