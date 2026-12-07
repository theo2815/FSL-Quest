# Hosted Supabase settings checklist

No keys, project addresses or OAuth client IDs go in this file.
Every hosted project is verified against this checklist by the owner after every hand push.

- `supabase config push`: exists, carries: properties declared in local config (data API, database, SSL and network restrictions, auth, realtime, storage, database webhooks; undeclared properties are left unchanged; preview first with `supabase config diff`)
- Postgres major version (`config.toml`): `17`
- Region: `Singapore`

## Test project

Ticked:

| Done | Setting | Hosted requirement | config.toml says |
|---|---|---|---|
| [ ] | Email sign-in | Enabled (for the test-only login only) | `[auth.email]` `enabled = true`, `enable_confirmations = false` |
| [ ] | Anonymous and phone sign-ins | Disabled | `[auth]` `enable_anonymous_sign_ins = false`, `[auth.sms]` `enabled = false` |
| [ ] | Google provider | Enabled with test Google accounts only | `[auth.external.google]` `enabled = false` (local stack keeps Google off) |
| [ ] | Redirect allow-list | Exactly the test site callback and `http://localhost:4173/auth/callback` (no wildcard) | `[auth]` `site_url = "http://localhost:4173"`, `additional_redirect_urls = ["http://localhost:4173/auth/callback"]` |
| [ ] | Storage | No storage bucket exists (dashboard switch to disable Storage: `not checked`) | `[storage]` `enabled = false` |
| [ ] | `pg_cron` extension | Extension `pg_cron` created and one test job seen to run (owner check) | Not in `config.toml` (database extension) |
| [ ] | JWT expiry | Equal to `config.toml` (`3600` seconds) | `[auth]` `jwt_expiry = 3600` |
| [ ] | Schema and migrations | Pushed by hand; `supabase migration list` output verified | `[db.migrations]` `enabled = true`, `[db.seed]` `enabled = false` |

## Real project

Ticked:

| Done | Setting | Hosted requirement | config.toml says |
|---|---|---|---|
| [ ] | Email, phone and anonymous sign-ins | All disabled | `[auth]` `enable_anonymous_sign_ins = false`, `[auth.sms]` `enabled = false`, `[auth.email]` `enabled = true` (local only) |
| [ ] | Google provider | Only Google enabled | `[auth.external.google]` `enabled = false` (local only) |
| [ ] | Redirect allow-list | Production callback only: no wildcard, no preview address, no `localhost` | `[auth]` `site_url = "http://localhost:4173"`, `additional_redirect_urls = ["http://localhost:4173/auth/callback"]` (local only) |
| [ ] | Google consent screen | `openid email` scopes only | Not in `config.toml` (Google Cloud Console) |
| [ ] | Postgres major version and extensions | Postgres `17` and matching extensions | `[db]` `major_version = 17` |
| [ ] | Storage | No storage bucket exists (dashboard switch to disable Storage: `not checked`) | `[storage]` `enabled = false` |
| [ ] | JWT expiry | Equal to `config.toml` (`3600` seconds) | `[auth]` `jwt_expiry = 3600` |
| [ ] | Schema and migrations | Pushed by hand; `supabase migration list` output verified | `[db.migrations]` `enabled = true`, `[db.seed]` `enabled = false` |
