# supabase/: the database

Local rules only. The root `AGENTS.md` is the rulebook. Details: vault `_project/architecture/code-structure.md` § 5.

CLI: 3.5.0

## Commands
- `supabase start`
- `supabase stop`
- `supabase db reset`
- `supabase test db`
- `supabase migration new <name>`
- `python -X utf8 tools/verify.py supabase`

## Local stack token
- One local stack on the laptop, held by one task at a time through `- Holds: supabase` on the vault `ACTIVE.md`.
- Always run `supabase stop` before removing `- Holds: supabase` from `ACTIVE.md` (including when stopping early).

## Migrations and rules
- Functions live in migrations. A change to a function, a policy or a grant is a new migration made with `supabase migration new <snake_case_name>`, holding the whole `create or replace function` text. A migration file that is on `main` is never edited. The newest text of a function is the last migration that names it. There is no `supabase/schemas/` folder.
- The apps call SQL functions; they never write a result into a table. The shape of a released function never changes: add a new name.
- `functions/delete-account` is the only server function.
- `seed.sql` is for the laptop and the test project, never the study project.
- No key or password in this folder.

## Local facts
- Config generation (CLI 3.5.0): `supabase init` runs non-interactively by default (`--interactive` is opt-in) and writes `supabase/config.jsonc`; `supabase config convert --to toml` converts it to `supabase/config.toml`. Key spelling differences from older templates: `[auth.email] enabled = true` (not `enable_signup`) and `[auth.sms] enabled = false` (not `enable_signup`); `[storage] enabled = false` is supported in `config.toml`.
- Local start exclude list (`-x`): `studio,imgproxy,storage-api,realtime,logflare,vector,supavisor,edge-runtime,mailpit`
- pg_cron: ran on the local stack, CLI 3.5.0, 2026-12-07: yes
- per-folder stacks: tried 2026-12-07, CLI 3.5.0: works (with `experimental.stack = true`, fixed ports removed, and capability names `-x realtime,storage,functions,studio,mail,analytics,pooler`; the token rule stays in force)
