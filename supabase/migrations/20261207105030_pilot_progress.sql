-- Pilot progress table and unreleased sync_progress RPC (S4-02: SR-08, SR-09, NFR-14, NFR-39).
-- Apps never read or write public.progress_best directly; they call public.sync_progress.

create table public.progress_best (
  user_id uuid not null references auth.users (id) on delete cascade,
  id text not null check (char_length(id) <= 64 and id ~ '^(lesson|challenge|final)-[a-z0-9-]{1,54}$'),
  kind text not null check (kind in ('lesson', 'challenge', 'final')),
  quiz integer not null check (quiz between 0 and 100),
  stars integer not null check (stars between 0 and 3),
  points integer not null check (points between 0 and 100000),
  completed boolean not null,
  quiz_passed boolean not null,
  sign_check_passed boolean not null,
  passed_at timestamptz,
  changed_at timestamptz not null default now(),
  primary key (user_id, id)
);

alter table public.progress_best enable row level security;

revoke all on table public.progress_best from public, anon, authenticated;

create or replace function public.sync_progress(build integer, items jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_uid uuid;
  v_item jsonb;
  v_id text;
  v_kind text;
  v_quiz integer;
  v_stars integer;
  v_points integer;
  v_completed boolean;
  v_quiz_passed boolean;
  v_sign_check_passed boolean;
  v_passed_at timestamptz;
  v_changed_at timestamptz;
  v_row_count integer;
  v_saved integer := 0;
begin
  v_uid := auth.uid();
  if v_uid is null then
    raise exception 'not_signed_in' using errcode = 'PT401';
  end if;

  if items is null or pg_catalog.jsonb_typeof(items) <> 'array' then
    raise exception 'bad_input' using errcode = 'PT400';
  end if;

  for v_item in select value from pg_catalog.jsonb_array_elements(items) loop
    if pg_catalog.jsonb_typeof(v_item) <> 'object' then
      raise exception 'bad_input' using errcode = 'PT400';
    end if;

    v_id := v_item->>'id';
    v_kind := v_item->>'kind';
    if v_id is null
       or pg_catalog.char_length(v_id) > 64
       or v_id !~ '^(lesson|challenge|final)-[a-z0-9-]{1,54}$'
       or v_kind is null
       or v_kind not in ('lesson', 'challenge', 'final')
       or v_id not like (v_kind || '-%') then
      raise exception 'bad_input' using errcode = 'PT400';
    end if;

    begin
      v_quiz := (v_item->>'quiz')::integer;
      v_stars := (v_item->>'stars')::integer;
      v_points := (v_item->>'points')::integer;
      v_completed := (v_item->>'completed')::boolean;
      v_quiz_passed := (v_item->>'quizPassed')::boolean;
      v_sign_check_passed := (v_item->>'signCheckPassed')::boolean;
      if v_item->'passedAt' is null or pg_catalog.jsonb_typeof(v_item->'passedAt') = 'null' then
        v_passed_at := null;
      elsif pg_catalog.jsonb_typeof(v_item->'passedAt') <> 'string' then
        raise exception 'bad_input' using errcode = 'PT400';
      else
        v_passed_at := (v_item->>'passedAt')::timestamptz;
        if not pg_catalog.isfinite(v_passed_at) then
          raise exception 'bad_input' using errcode = 'PT400';
        end if;
      end if;

      if v_item->'changedAt' is null or pg_catalog.jsonb_typeof(v_item->'changedAt') = 'null' then
        v_changed_at := pg_catalog.now();
      elsif pg_catalog.jsonb_typeof(v_item->'changedAt') <> 'string' then
        raise exception 'bad_input' using errcode = 'PT400';
      else
        v_changed_at := (v_item->>'changedAt')::timestamptz;
        if not pg_catalog.isfinite(v_changed_at) then
          raise exception 'bad_input' using errcode = 'PT400';
        end if;
      end if;

      insert into public.progress_best (
        user_id,
        id,
        kind,
        quiz,
        stars,
        points,
        completed,
        quiz_passed,
        sign_check_passed,
        passed_at,
        changed_at
      ) values (
        v_uid,
        v_id,
        v_kind,
        v_quiz,
        v_stars,
        v_points,
        v_completed,
        v_quiz_passed,
        v_sign_check_passed,
        v_passed_at,
        v_changed_at
      ) on conflict (user_id, id) do nothing;
    exception
      when data_exception
        or check_violation
        or not_null_violation then
        raise exception 'bad_input' using errcode = 'PT400';
    end;

    get diagnostics v_row_count = row_count;
    v_saved := v_saved + v_row_count;
  end loop;

  return pg_catalog.jsonb_build_object('saved', v_saved);
end;
$$;

revoke execute on function public.sync_progress(integer, jsonb) from public, anon;
grant execute on function public.sync_progress(integer, jsonb) to authenticated;
