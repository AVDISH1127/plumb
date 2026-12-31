-- Plumb Supabase Schema & Hardened RLS Policies
-- Run once in your own Supabase project's SQL Editor:
--   https://supabase.com/dashboard/project/YOUR_PROJECT_REF/sql
--
-- Also enable Google under Authentication -> Providers -> Google,
-- and configure your allowed Redirect URL(s) under Authentication -> URL Configuration.
-- Do NOT commit real project URLs, publishable keys, or service-role keys.

begin;

-- 1. Personal synced vault (strictly owner-isolated)
create table if not exists public.plumb_vault (
  user_id uuid not null references auth.users(id) on delete cascade,
  profile_id text not null,
  payload jsonb not null,
  encrypted boolean not null default false,
  rev bigint not null default 1,
  checksum text not null default '',
  device_id text not null default '',
  updated_at timestamptz not null default now(),
  primary key (user_id, profile_id)
);

alter table public.plumb_vault enable row level security;

-- Remove the legacy policy which allowed other signed-in users to list share envelopes.
drop policy if exists "Users read own vault or unexpired share codes" on public.plumb_vault;

drop policy if exists "Users manage own vault" on public.plumb_vault;
create policy "Users manage own vault"
  on public.plumb_vault
  for all
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

-- 2. Ephemeral 24h encrypted PC <-> Mobile share envelopes (NO blanket SELECT access)
create table if not exists public.plumb_shares (
  id uuid primary key default gen_random_uuid(),
  code text unique not null check (code ~ '^[A-Z0-9]{6,12}$'),
  owner_id uuid not null references auth.users(id) on delete cascade,
  payload text not null,
  expires_at timestamptz not null default (now() + interval '24 hours'),
  created_at timestamptz not null default now(),
  check (expires_at > created_at and expires_at <= created_at + interval '25 hours')
);

alter table public.plumb_shares enable row level security;

-- Remove legacy blanket SELECT policy that allowed listing all unexpired shares across users.
drop policy if exists "Authenticated users read unexpired shares by code" on public.plumb_shares;

-- Owners can only manage (create, view, delete) their own share rows.
drop policy if exists "Owners create and delete shares" on public.plumb_shares;
drop policy if exists "Owners manage own shares" on public.plumb_shares;
create policy "Owners manage own shares"
  on public.plumb_shares
  for all
  to authenticated
  using (auth.uid() = owner_id)
  with check (auth.uid() = owner_id);

-- Exact-code-only lookup RPC:
-- - SECURITY DEFINER with explicit safe search_path (public, pg_temp)
-- - Requires authenticated caller (auth.uid() is not null)
-- - Validates exact alphanumeric code format (6..12 uppercase chars; no wildcards/lists)
-- - Enforces expiration server-side (expires_at > now())
-- - Returns only (code, payload, expires_at) for at most 1 matching row (no owner_id / id)
drop function if exists public.get_plumb_share_by_code(text);
create function public.get_plumb_share_by_code(p_code text)
returns table (
  code text,
  payload text,
  expires_at timestamptz
)
language plpgsql
stable
security definer
set search_path = public, pg_temp
as $$
declare
  normalized_code text;
begin
  if auth.uid() is null then
    raise exception 'Authentication required' using errcode = '42501';
  end if;

  if p_code is null then
    return;
  end if;

  normalized_code := upper(btrim(p_code));
  if normalized_code !~ '^[A-Z0-9]{6,12}$' then
    return;
  end if;

  return query
    select s.code, s.payload, s.expires_at
    from public.plumb_shares as s
    where s.code = normalized_code
      and s.expires_at > now()
    limit 1;
end;
$$;

-- Least-privilege grants
revoke all on table public.plumb_vault from public, anon, authenticated;
revoke all on table public.plumb_shares from public, anon, authenticated;
revoke all on function public.get_plumb_share_by_code(text) from public, anon, authenticated;

grant usage on schema public to authenticated;
grant select, insert, update, delete on table public.plumb_vault to authenticated;
grant select, insert, delete on table public.plumb_shares to authenticated;
grant execute on function public.get_plumb_share_by_code(text) to authenticated;

notify pgrst, 'reload schema';

commit;
