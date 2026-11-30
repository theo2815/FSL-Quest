# supabase/: the database

Local rules only. The root `AGENTS.md` is the rulebook. Not set up yet: that is Phase B1, which adds the commands here. Details: vault `_project/architecture/code-structure.md` § 5.

- Migration files are named by time, made by the Supabase tool. The newest text of each SQL function sits in one file.
- The apps call SQL functions; they never write a result into a table. The shape of a released function never changes: add a new name.
- `functions/delete-account` is the only server function.
- `seed.sql` is for the laptop and the test project, never the study project.
- No key or password in this folder.
