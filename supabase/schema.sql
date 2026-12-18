-- Emobilize cloud tables. Run once in the Supabase SQL editor.
-- Each table mirrors a Room table in core/data/local/EmobilizeDatabase.kt. Rows belong to the
-- signed-in user: user_id defaults to auth.uid(), and row level security hides other users' rows.
-- Deletes are soft (deleted = true) so they reach every device; the app never deletes a row.

create table public.categories (
    user_id uuid not null default auth.uid() references auth.users on delete cascade,
    id bigint not null,
    name text not null,
    color integer not null,
    code text not null,
    updated_at bigint not null,
    server_updated_at bigint not null default (extract(epoch from clock_timestamp()) * 1000)::bigint,
    deleted boolean not null default false,
    primary key (user_id, id)
);

create table public.tasks (
    user_id uuid not null default auth.uid() references auth.users on delete cascade,
    id bigint not null,
    name text not null,
    category_id bigint,
    date date,
    time text,
    priority text,
    range_start_date date,
    range_start_time text,
    range_end_date date,
    range_end_time text,
    event_type text not null,
    event_end_time text,
    reminder text not null,
    description text not null default '',
    estimate_minutes integer,
    status text not null,
    updated_at bigint not null,
    server_updated_at bigint not null default (extract(epoch from clock_timestamp()) * 1000)::bigint,
    deleted boolean not null default false,
    primary key (user_id, id)
);

create table public.blocks (
    user_id uuid not null default auth.uid() references auth.users on delete cascade,
    id bigint not null,
    date date not null,
    title text not null,
    start_hour real not null,
    end_hour real not null,
    category_id bigint not null,
    reminder text not null,
    days_of_week text not null default '',
    end_date date,
    updated_at bigint not null,
    server_updated_at bigint not null default (extract(epoch from clock_timestamp()) * 1000)::bigint,
    deleted boolean not null default false,
    primary key (user_id, id)
);

create index categories_sync_idx on public.categories (user_id, server_updated_at);
create index tasks_sync_idx on public.tasks (user_id, server_updated_at);
create index blocks_sync_idx on public.blocks (user_id, server_updated_at);

create index categories_tombstone_idx on public.categories (server_updated_at) where deleted = true;
create index tasks_tombstone_idx on public.tasks (server_updated_at) where deleted = true;
create index blocks_tombstone_idx on public.blocks (server_updated_at) where deleted = true;

-- Server-assigned timestamp for delta pull cursor so device clock skew cannot skip updates.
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

create trigger categories_server_updated_at
    before insert or update on public.categories
    for each row execute function public.set_server_updated_at();

create trigger tasks_server_updated_at
    before insert or update on public.tasks
    for each row execute function public.set_server_updated_at();

create trigger blocks_server_updated_at
    before insert or update on public.blocks
    for each row execute function public.set_server_updated_at();

alter table public.categories enable row level security;
alter table public.tasks enable row level security;
alter table public.blocks enable row level security;

create policy "Own categories" on public.categories for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Own tasks" on public.tasks for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "Own blocks" on public.blocks for all to authenticated
    using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

-- The app never deletes rows (it writes tombstones), so the signed-in role only needs read, insert and update.
-- Supabase default privileges may still grant delete, so revoke it explicitly.
grant select, insert, update on public.categories, public.tasks, public.blocks to authenticated;
revoke delete on public.categories, public.tasks, public.blocks from authenticated;

-- Periodic tombstone purge (only for server-side scheduled jobs, never callable by clients).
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
