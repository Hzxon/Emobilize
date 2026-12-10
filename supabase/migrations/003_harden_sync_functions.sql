-- Hardening for existing Emobilize Supabase projects (v2 -> v3).

-- Fix the search_path of the trigger function (Supabase linter 0011). It only uses built-ins,
-- which live in pg_catalog and are always searched, so the empty path is safe.
create or replace function public.set_server_updated_at()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    new.server_updated_at := (extract(epoch from clock_timestamp()) * 1000)::bigint;
    return new;
end;
$$;

-- The app never deletes rows: it writes tombstones (deleted = true) and only the purge job below
-- removes them. `grant` does not remove Supabase's default privileges, so revoke delete explicitly.
-- The "for all" RLS policies stay as they are; without the delete privilege they cannot delete.
revoke delete on public.categories, public.tasks, public.blocks from authenticated;

-- The tombstone purge needs the pg_cron extension. Enable it by hand first (Dashboard ->
-- Database -> Extensions -> pg_cron); this block skips scheduling when it is not enabled.
do $$
begin
    if exists (select 1 from pg_catalog.pg_extension where extname = 'pg_cron') then
        perform cron.schedule('purge-old-tombstones', '0 3 * * *', 'select public.purge_old_tombstones(60);');
    else
        raise notice 'pg_cron is not enabled: tombstones are not purged until you enable it and re-run this block.';
    end if;
end;
$$;
