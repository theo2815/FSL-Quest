begin;
create extension if not exists pgtap with schema extensions;
select plan(12);

-- Insert two test users A and B as database owner.
insert into auth.users (
  id,
  instance_id,
  aud,
  role,
  email,
  encrypted_password,
  email_confirmed_at,
  created_at,
  updated_at,
  raw_app_meta_data,
  raw_user_meta_data
) values (
  '11111111-1111-4111-8111-111111111111',
  '00000000-0000-0000-0000-000000000000',
  'authenticated',
  'authenticated',
  'pilot-a@example.invalid',
  '',
  now(),
  now(),
  now(),
  '{"provider":"email","providers":["email"]}'::jsonb,
  '{}'::jsonb
), (
  '22222222-2222-4222-8222-222222222222',
  '00000000-0000-0000-0000-000000000000',
  'authenticated',
  'authenticated',
  'pilot-b@example.invalid',
  '',
  now(),
  now(),
  now(),
  '{"provider":"email","providers":["email"]}'::jsonb,
  '{}'::jsonb
);

-- 1: as anon, sync_progress(1, '[]') throws 42501
set local role anon;
select throws_ok(
  $$select public.sync_progress(1, '[]'::jsonb)$$,
  '42501',
  null,
  '1: anon cannot execute sync_progress'
);
reset role;

-- 2: as authenticated with claims {"role":"authenticated"} and no sub, throws PT401 / not_signed_in
set local role authenticated;
set local "request.jwt.claims" to '{"role":"authenticated"}';
select throws_ok(
  $$select public.sync_progress(1, '[]'::jsonb)$$,
  'PT401',
  'not_signed_in',
  '2: authenticated without sub raises PT401 not_signed_in'
);
reset role;

-- 3: user A sends one best item (lesson-alphabet-1, stars 2) and gets {"saved": 1}
set local role authenticated;
set local "request.jwt.claims" to '{"sub":"11111111-1111-4111-8111-111111111111","role":"authenticated"}';
select is(
  public.sync_progress(
    1,
    '[{"id":"lesson-alphabet-1","kind":"lesson","quiz":4,"stars":2,"points":100,"completed":true,"quizPassed":true,"signCheckPassed":false,"passedAt":"2026-12-07T00:00:00Z"}]'::jsonb
  ),
  '{"saved": 1}'::jsonb,
  '3: user A sends lesson-alphabet-1 with stars 2 and gets saved 1'
);
reset role;

-- 4: owner sees exactly one row for A
select is(
  (select count(*) from public.progress_best where user_id = '11111111-1111-4111-8111-111111111111'),
  1::bigint,
  '4: owner sees exactly one row for user A'
);

-- 5: B's select count(*) from public.progress_best throws 42501
set local role authenticated;
set local "request.jwt.claims" to '{"sub":"22222222-2222-4222-8222-222222222222","role":"authenticated"}';
select throws_ok(
  $$select count(*) from public.progress_best$$,
  '42501',
  null,
  '5: authenticated user B cannot select from public.progress_best'
);
reset role;

-- 6: B's direct insert throws 42501
set local role authenticated;
set local "request.jwt.claims" to '{"sub":"22222222-2222-4222-8222-222222222222","role":"authenticated"}';
select throws_ok(
  $$insert into public.progress_best (user_id, id, kind, quiz, stars, points, completed, quiz_passed, sign_check_passed)
    values ('22222222-2222-4222-8222-222222222222', 'lesson-alphabet-1', 'lesson', 5, 3, 150, true, true, false)$$,
  '42501',
  null,
  '6: authenticated user B cannot insert directly into public.progress_best'
);
reset role;

-- 7: B sends the same id with stars 3, gets {"saved": 1}, and owner counts 2 rows for that id
set local role authenticated;
set local "request.jwt.claims" to '{"sub":"22222222-2222-4222-8222-222222222222","role":"authenticated"}';
select set_config(
  'fslq.b_reply',
  public.sync_progress(
    1,
    '[{"id":"lesson-alphabet-1","kind":"lesson","quiz":5,"stars":3,"points":150,"completed":true,"quizPassed":true,"signCheckPassed":false,"passedAt":"2026-12-07T00:00:00Z"}]'::jsonb
  )::text,
  true
);
reset role;
select is(
  jsonb_build_object(
    'reply', current_setting('fslq.b_reply')::jsonb,
    'count', (select count(*) from public.progress_best where id = 'lesson-alphabet-1')
  ),
  '{"reply": {"saved": 1}, "count": 2}'::jsonb,
  '7: user B saves lesson-alphabet-1 with stars 3 and owner counts 2 rows for that id'
);

-- 8: A's row still has stars 2
select is(
  (select stars from public.progress_best where user_id = '11111111-1111-4111-8111-111111111111' and id = 'lesson-alphabet-1'),
  2,
  '8: user A row still has stars 2'
);

-- 9: anon's select on the table throws 42501
set local role anon;
select throws_ok(
  $$select count(*) from public.progress_best$$,
  '42501',
  null,
  '9: anon cannot select from public.progress_best'
);
reset role;

-- 10: anon's direct insert throws 42501
set local role anon;
select throws_ok(
  $$insert into public.progress_best (user_id, id, kind, quiz, stars, points, completed, quiz_passed, sign_check_passed)
    values ('11111111-1111-4111-8111-111111111111', 'lesson-alphabet-2', 'lesson', 1, 1, 10, true, true, false)$$,
  '42501',
  null,
  '10: anon cannot insert directly into public.progress_best'
);
reset role;

-- 11: A sends an item with id 'x y' and it throws PT400 with message bad_input
set local role authenticated;
set local "request.jwt.claims" to '{"sub":"11111111-1111-4111-8111-111111111111","role":"authenticated"}';
select throws_ok(
  $$select public.sync_progress(
    1,
    '[{"id":"x y","kind":"lesson","quiz":1,"stars":1,"points":10,"completed":true,"quizPassed":true,"signCheckPassed":false,"passedAt":null}]'::jsonb
  )$$,
  'PT400',
  'bad_input',
  '11: invalid id raises PT400 bad_input'
);
reset role;

-- 12: relrowsecurity of public.progress_best is true
select is(
  (select c.relrowsecurity
   from pg_catalog.pg_class c
   join pg_catalog.pg_namespace n on n.oid = c.relnamespace
   where n.nspname = 'public' and c.relname = 'progress_best'),
  true,
  '12: row level security is enabled on public.progress_best'
);

select * from finish();
rollback;
