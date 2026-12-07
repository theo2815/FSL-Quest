begin;
create extension if not exists pgtap with schema extensions;
create extension if not exists pg_cron with schema pg_catalog;
select plan(5);

select has_extension('pg_cron', '1: pg_cron extension is installed');

select ok(
  cron.schedule('trial-noop', '0 3 * * *', 'select 1') > 0,
  '2: cron.schedule returns a positive job number'
);

select is(
  (select count(*) from cron.job where jobname = 'trial-noop'),
  1::bigint,
  '3: cron.job has one row named trial-noop'
);

select is(
  cron.unschedule('trial-noop'),
  true,
  '4: cron.unschedule returns true'
);

select is(
  (select count(*) from cron.job where jobname = 'trial-noop'),
  0::bigint,
  '5: cron.job has no trial-noop row after unschedule'
);

select * from finish();
rollback;
