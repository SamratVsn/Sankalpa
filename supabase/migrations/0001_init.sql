-- Sankalpa 0001_init.sql — forward schema for Supabase Postgres.
-- Beta app ships with syncEnabled = false and never calls vault_items.
-- Every table is RLS-enabled and default-deny; policies scope rows to auth.uid().
-- (select auth.uid()) is used so the planner can cache the auth call per statement.

-- Mirror of auth.users for app-level profile data
create table public.users (
    id uuid primary key references auth.users(id) on delete cascade,
    display_name text,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);
alter table public.users enable row level security;

create policy "users_select_own" on public.users
    for select using ((select auth.uid()) = id);
create policy "users_insert_own" on public.users
    for insert with check ((select auth.uid()) = id);
create policy "users_update_own" on public.users
    for update using ((select auth.uid()) = id) with check ((select auth.uid()) = id);
create policy "users_delete_own" on public.users
    for delete using ((select auth.uid()) = id);

-- Cards: non-secret, sync-eligible, Last-Write-Wins by updated_at. sync_status is client-only and absent here.
create table public.cards (
    id uuid primary key,
    user_id uuid not null references auth.users(id) on delete cascade,
    title text,
    body text not null check (char_length(body) between 1 and 2000),
    kind text not null check (kind in ('INTENTION','YEARLY','EVENT','TASK','LEARNING')),
    bucket text not null default 'DO' check (bucket in ('DO','FOLLOW_UP','EXPLORE','REMEMBER')),
    is_completed boolean not null default false,
    completed_at timestamptz,
    people_met jsonb not null default '[]'::jsonb,
    tags jsonb not null default '[]'::jsonb,
    due_at timestamptz,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    source text not null default 'MANUAL' check (source in ('MANUAL','IMPORTED','AI','MCP')),
    is_deleted boolean not null default false,
    priority text not null default 'MEDIUM' check (priority in ('LOW','MEDIUM','HIGH'))
);
create index cards_user_updated_idx on public.cards (user_id, updated_at);
alter table public.cards enable row level security;

create policy "cards_select_own" on public.cards
    for select using ((select auth.uid()) = user_id);
create policy "cards_insert_own" on public.cards
    for insert with check ((select auth.uid()) = user_id);
create policy "cards_update_own" on public.cards
    for update using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "cards_delete_own" on public.cards
    for delete using ((select auth.uid()) = user_id);

-- Vault items: sealed ciphertext only (AES-256-GCM ciphertext||tag + 12-byte IV). Never plaintext, never the key.
-- Beta app code does not read or write this table; opt-in encrypted-blob sync is a separate approved feature.
create table public.vault_items (
    id uuid primary key,
    user_id uuid not null references auth.users(id) on delete cascade,
    ciphertext bytea not null,
    iv bytea not null check (octet_length(iv) = 12),
    version smallint not null default 1,
    created_at timestamptz not null,
    updated_at timestamptz not null,
    is_deleted boolean not null default false
);
create index vault_items_user_updated_idx on public.vault_items (user_id, updated_at);
alter table public.vault_items enable row level security;

create policy "vault_select_own" on public.vault_items
    for select using ((select auth.uid()) = user_id);
create policy "vault_insert_own" on public.vault_items
    for insert with check ((select auth.uid()) = user_id);
create policy "vault_update_own" on public.vault_items
    for update using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "vault_delete_own" on public.vault_items
    for delete using ((select auth.uid()) = user_id);

grant select, insert, update, delete on public.users, public.cards, public.vault_items to authenticated;
revoke all on public.users, public.cards, public.vault_items from anon;
