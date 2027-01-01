begin;
create extension if not exists pgtap with schema extensions;
select plan(2);

-- The query is text, so it is read only when the table is there: the local stack runs without storage.
select is_empty(
  case when to_regclass('storage.buckets') is null then 'select 1 where false' else 'select id from storage.buckets' end,
  'SR-07: no storage bucket exists'
);

select is_empty(
  case when to_regclass('storage.objects') is null then 'select 1 where false' else 'select id from storage.objects' end,
  'SR-07: no storage object exists'
);

select * from finish();
rollback;
