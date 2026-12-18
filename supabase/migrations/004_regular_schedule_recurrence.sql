-- Incremental migration for existing Emobilize Supabase projects (v3 -> v4).
-- Adds weekly recurrence columns (days_of_week, end_date) to public.blocks.

alter table public.blocks
    add column if not exists days_of_week text not null default '',
    add column if not exists end_date date;
