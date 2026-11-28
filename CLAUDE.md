@AGENTS.md

## Claude-only notes
Everything above applies to Claude too. These are Claude Code mechanics; other agents can ignore them.

- The `UserPromptSubmit` hook in `.claude/settings.json` adds `.claude/preflight-reminder.txt` to every prompt. It is a reminder only; the rules live in `AGENTS.md`.
- `.claude/settings.local.json` holds this machine's permission allowlist and is gitignored.
