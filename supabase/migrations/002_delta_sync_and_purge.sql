-- Incremental migration for existing Emobilize Supabase projects (v1 -> v2).
-- Adds server_updated_at, delta sync indexes, server timestamp trigger, and tombstone purge.

alter table public.categories
    add column if not exists server_updated_at bigint not null default (extract(epoch from clock_timestamp()) * 1000)::bigint;

alter table public.tasks
    add column if not exists server_updated_at bigint not null default (extract(epoch from clock_timestamp()) * 1000)::bigint;

alter table public.blocks
    add column if not exists server_updated_at bigint not null default (extract(epoch from clock_timestamp()) * 1000)::bigint;

create index if not exists categories_sync_idx on public.categories (user_id, server_updated_at);
create index if not exists tasks_sync_idx on public.tasks (user_id, server_updated_at);
create index if not exists blocks_sync_idx on public.blocks (user_id, server_updated_at);

create index if not exists categories_tombstone_idx on public.categories (server_updated_at) where deleted = true;
create index if not exists tasks_tombstone_idx on public.tasks (server_updated_at) where deleted = true;
create index if not exists blocks_tombstone_idx on public.blocks (server_updated_at) where deleted = true;

create or replace function public.set_server_updated_at()
returns trigger
language plpgsql
as $$
begin
    new.server_updated_at := (extract(epoch from clock_timestamp()) * 1000)::bigint;
    return new;
end;
$$;

drop trigger if exists categories_server_updated_at on public.categories;
create trigger categories_server_updated_at
    before insert or update on public.categories
    for each row execute function public.set_server_updated_at();

drop trigger if exists tasks_server_updated_at on public.tasks;
create trigger tasks_server_updated_at
    before insert or update on public.tasks
    for each row execute function public.set_server_updated_at();

drop trigger if exists blocks_server_updated_at on public.blocks;
create trigger blocks_server_updated_at
    before insert or update on public.blocks
    for each row execute function public.set_server_updated_at();

create or replace function public.purge_old_tombstones(retention_days integer default 60)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
    cutoff bigint := (extract(epoch from (clock_timestamp() - make_interval(days => retention_days))) * 1000)::bigint;
begin
    delete from public.tasks where deleted = true and server_updated_at < cutoff;
    delete from public.blocks where deleted = true and server_updated_at < cutoff;
    delete from public.categories where deleted = true and server_updated_at < cutoff;
end;
$$;

revoke all on function public.purge_old_tombstones(integer) from public, anon, authenticated;

-- Enable pg_cron in Supabase Dashboard (Database -> Extensions -> pg_cron), then run:
-- select cron.schedule('purge-old-tombstones', '0 3 * * *', $$select public.purge_old_tombstones(60);$$);
