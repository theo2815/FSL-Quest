# AGENTS.md: FSL QUEST

Context for AI coding agents working in this folder. **This is the one rulebook for every agent:** `CLAUDE.md` and `GEMINI.md` only import it. Never keep a second copy; edit here.

**One home per fact:** a fact that changes when the code changes lives with the code; *why* we chose something lives in the vault. Never copy a value into a second doc; point to its home.

## What this is
**FSL QUEST: Learn, Play, Sign**: a gamified Android app and website (same features) that teaches basic Filipino Sign Language (FSL), with written text in English, Filipino and Cebuano and a camera check that verifies the user's signs. Public lessons are open to everyone; FSL teachers can also create classes that their students join with a code. It's built for a nursing research capstone (NCM-Research, CIT-U). The owner of this folder is the developer. A group of four nursing students owns the research paper. **The app leads and the paper follows it** (owner, 2026-11-28): build the app right, and tell the group what the paper must now say. The paper must catch up before the ethics review and testing.

## Source of truth: the second brain
All research, design and decisions live in the Obsidian vault:

`C:\Users\Theo Cedric Chan\Documents\Obsidian Vault\FSL-Quest-Second-Brain` (repo https://github.com/theo2815/FSL-Quest-Second-Brain)

The development team is the developer plus AI agents (Claude Code, Codex, Gemini). The vault is the team's shared documentation. Read it before working, and write decisions back to it.

**Session start:** read the vault's own `AGENTS.md` first and follow it. It holds the session steps, the `ACTIVE.md` board (claim your work there so agents don't collide) and the hand-off rules. This file does not repeat them.

**Keep the vault pushed:** every vault change is committed and pushed to GitHub in the same session, so the other agents always start from the latest. Steps: the vault `AGENTS.md` § Git.

## Status
Not recorded here, because it goes out of date as soon as code changes. Read the vault `VAULT-INDEX.md` (phase per module) and `ACTIVE.md` (work in flight).

## Rules any code must follow
- Signs are always **FSL, never ASL**. The language setting only changes the written text.
- Camera frames are processed **on the device**. Never save or upload camera video.
- The app **works offline**. Guest mode needs no account and collects no personal data.
- Sign Check verifies **only the requested sign**. Never present it as a translator.
- A broken camera must never block a user: **"Skip for now"** always exists.
- The certificate says **completion, not FSL proficiency**.
- Account data falls under the Philippine Data Privacy Act (RA 10173).

## Engineering discipline (before the first line of code)
Bias toward caution over speed. For a truly trivial task (a typo, a one-line edit, a lookup) use judgment.

1. **Confirm before acting.** If a request is unclear, restate it in one sentence, name the ambiguity and the readings you are choosing between, and ask. One extra question beats the wrong build.
2. **Think before coding.** State your assumptions. If a simpler approach exists, say so and push back.
3. **Simplicity first.** The minimum code that solves the problem: no features nobody asked for, no abstractions for single-use code, no error handling for impossible cases.
4. **Surgical changes.** Touch only what you must and match the existing style. Remove only the leftovers your own change creates; flag older dead code, don't delete it.
5. **Goal-driven.** Turn the task into a check you can run ("fix the bug" becomes "a test that reproduces it, then passes"). Loop until the check passes.

## Git and commits
- **One branch per task, merged into `main` only on green CI** (owner, 2026-12-02). GitHub protects `main`: it refuses a direct push, a force push, a deletion and a merge before the checks pass, for admins too. The vault is not affected: it still pushes straight to its own `main`.
  1. **Start** from the code folder: `git fetch`; look at the last `main` run (`gh run list --branch main --workflow checks.yml --limit 1`): red means fix it first, on its own branch; still running is fine. Then `git worktree add --no-track -b <task> ../FSL-Quest-<task> origin/main` (the task in lower case, such as `ub-14`). Work only in that new folder: two sessions share the code folder, and a checkout there would switch the other session's files. A new worktree has no `web/node_modules`: run `npm ci` in its `web/` before the website checks.
  2. **Finish:** run the checks (the heavy ones, `verify.py`, Playwright and Gradle, through `tools/heavy.py`, so sessions on one laptop take turns). Run long checks in the foreground, never in the background: a background check is stopped when the laptop is low on memory (owner, 2026-12-27). Then commit, `git push -u origin <task>`, then `gh pr create --base main --fill`.
  3. **Wait:** `gh pr checks <n> --watch`. Every CI job of the head commit must be green (a skipped job counts as passed). A red job is fixed on the branch and pushed again. Never merge past red.
  4. **Merge:** `gh pr merge <n> --merge`. The task's own commits reach `main` unchanged, so their hashes are the ones on `main` and the ones written down. The branch need not be up to date with `main` (as in QuickPitik). Do not wait for the `main` run after your merge: the pull request's checks already passed, and the next session's Start step looks at it (owner, 2026-12-08).
  5. **Clean up** from the code folder: `git pull --ff-only`; move `review/<task>/` from the worktree into the code folder's `review/` if it exists; `git worktree remove ../FSL-Quest-<task>` (if it says `Filename too long`, delete the leftover worktree folder with `cmd /c rd /s /q "\\?\<full path>"`; owner, 2026-12-27); `git branch -d <task>`; `git push origin --delete <task>`.
- Make new commits; never amend a pushed commit unless asked. Never force-push `main`.
- Never use `--no-verify` or skip signing unless the owner asks.
- Stage files by name; never `git add -A` or `git add .`.
- No agent or tool identity in commits: no `Co-Authored-By`, no session trailer, even when a tool's own reminder asks for one (owner, 2026-11-28; same house style as QuickPitik). Who did what goes on the vault board and journal.
- **Message:** a plain-English subject (72 characters or fewer, optional `area:` prefix) saying what changed, a blank line, then a 2 to 5 line body: what changed, why, and what it means for users or other code. Name the requirement IDs (FR, NFR, SR, F) it touches. Only a truly trivial change may be subject-only.
- Never commit `.env` files, keys or `.claude/settings.local.json`.

## Keeping notes in sync
When a decision changes, add a dated entry to `_project/decisions.md` in the vault (or the module's `decisions.md`) and update the related note. If a change affects what the paper promises, update `research-paper/notes/paper-changes.md` too, and add a row to `research-paper/group-approvals.md` when the group must decide it (paper wording, method, ethics, consent). Every code commit gets a Done one-liner in the vault module's `tasks.md`.

## Design guides
Read the matching guide in the vault's `Agent Skills/` **in full before** the work it covers (index: `Agent Skills/README.md`). Web UI: `Frontend Design.md`. Android UI: `Mobile Design.md`. A feature idea or an audit, before any plan: `Audit.md`. Work too big for one session: `Plan and Prompt.md`. A session that builds one task of a plan: `Worker Session.md`. An unattended plan run: `Conductor.md`.

## Where to find specifics (in the vault)

| I want to know... | Read |
|---|---|
| Who is working on what right now | `ACTIVE.md` |
| The phase of each module | `VAULT-INDEX.md` |
| What to build (FR, NFR, SR, F IDs) | `requirements/index.md` |
| What is built first (the phases and the IDs each one owns) | `plan/build-roadmap.md` |
| Where code goes, and which part may use which | `_project/architecture/code-structure.md` |
| App design, Sign Check, accounts and offline, FSL vs ASL | `app/notes/` |
| What the paper says vs. what we build | `research-paper/notes/paper-changes.md` |
| What the research group has agreed to | `research-paper/group-approvals.md` |
| Why a decision was made | `_project/decisions.md` and the module's `decisions.md` |
| Open questions (Q-IDs) | `_project/open-questions.md` |
| How every agent works (sub-agents, safe edits) | `_project/agent-policy.md` |

Shared write-up for the research group: https://docs.google.com/document/d/1dOsGnyev7jUkcq56TR20AWZ5j8Ju_WmFcvrquIl4nUg/edit
