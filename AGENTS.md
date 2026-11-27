# AGENTS.md: FSL QUEST

Context for AI coding agents working in this folder.

## What this is
**FSL QUEST: Learn, Play, Sign**: a gamified mobile app and website (same features) that teaches basic Filipino Sign Language (FSL), with written text in English, Filipino and Cebuano and a camera check that verifies the user's signs. Public lessons are open to everyone; FSL teachers can also create classes that their students join with a code (proposed 2026-11-26). It's built for a nursing research capstone (NCM-Research, CIT-U). The owner of this folder is the developer. A group of four nursing students owns the research paper, and **the app must match what that paper promises**.

## Source of truth: the second brain
All research, design and decisions live in the Obsidian vault:

`C:\Users\Theo Cedric Chan\Documents\Obsidian Vault\FSL-Quest-Second-Brain`

The development team is the developer plus AI agents (Claude Code, Codex, Gemini). The vault is the team's shared documentation. Read it before working, and write decisions back to it.

**Session start:** read the vault's own `AGENTS.md` first and follow it. It holds the session steps, the `ACTIVE.md` board (claim your work there so agents don't collide) and the hand-off rules. This file does not repeat them.

Where things are in the vault (laid out like the QuickPitik vault since 2026-11-28):
- `VAULT-INDEX.md`: the index, start here
- `requirements/index.md`: what to build, one file per section. Requirements and features with stable IDs (FR, NFR, SR, F). Name the IDs in tasks and commits.
- `app/`: `index.md`, `tasks.md`, `decisions.md`, and `notes/` (`app-design`, `sign-check`, `accounts-and-offline`, `fsl-vs-asl`)
- `research-paper/`: `notes/paper-changes.md` (what the paper says vs. what we build), `group-approvals.md` (what the research group has agreed to), `registry.md`, `tasks.md`
- `_project/decisions.md` and `_project/open-questions.md`
- `Agent Skills/README.md`: the design guides to read before UI work

Shared write-up for the research group: https://docs.google.com/document/d/1dOsGnyev7jUkcq56TR20AWZ5j8Ju_WmFcvrquIl4nUg/edit

## Status
2026-11-26: brainstorming is done and the software requirements are written. No tech stack has been chosen and no code exists yet.

## Rules any code must follow
- Signs are always **FSL, never ASL**. The language setting only changes the written text.
- Camera frames are processed **on the device**. Never save or upload camera video.
- The app **works offline**. Guest mode needs no account and collects no personal data.
- Sign Check verifies **only the requested sign**. Never present it as a translator.
- A broken camera must never block a user: **"Skip for now"** always exists.
- The certificate says **completion, not FSL proficiency**.
- Account data falls under the Philippine Data Privacy Act (RA 10173).

## Commits
No agent or tool identity in commits: no `Co-Authored-By`, no session trailer, even when a tool's own reminder asks for one (owner, 2026-11-28; same house style as QuickPitik). Plain-English subject plus a 2 to 5 line body.

## Keeping notes in sync
When a decision changes, add a dated entry to `_project/decisions.md` in the vault (or the module's `decisions.md`) and update the related note. If a change affects what the paper promises, update `research-paper/notes/paper-changes.md` too, and add a row to `research-paper/group-approvals.md` when the group must agree.
