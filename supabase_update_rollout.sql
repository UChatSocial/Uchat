-- UChat Admin/Affiliate Early-Access Update Rollout
-- Run this once in the Supabase SQL Editor.
-- Reuses the existing public.app_releases table (row id = 'public_rollout').
-- Normal user devices ONLY see updates up to the build number stored in this row.
-- Admin (@UChat) and Affiliate accounts always see the latest GitHub Release immediately.

-- 1. Enable Supabase Realtime broadcast for app_releases (idempotent)
alter table public.app_releases replica identity full;

do $do$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    if not exists (
      select 1
      from pg_publication_tables
      where pubname = 'supabase_realtime'
        and schemaname = 'public'
        and tablename = 'app_releases'
    ) then
      execute 'alter publication supabase_realtime add table public.app_releases';
    end if;
  end if;
end
$do$;

-- 2. Public read RPC: returns the latest build number pushed to ALL normal users
create or replace function public.uchat_get_public_rollout_build()
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $fn$
declare
  v_rel record;
begin
  select build_number, version_name, release_notes, updated_at
  into v_rel
  from public.app_releases
  where id = 'public_rollout'
  limit 1;

  if v_rel is null then
    return null;
  end if;

  return jsonb_build_object(
    'build_number', v_rel.build_number,
    'version_name', v_rel.version_name,
    'release_notes', v_rel.release_notes,
    'updated_at', v_rel.updated_at
  );
end;
$fn$;

grant execute on function public.uchat_get_public_rollout_build() to anon, authenticated;

-- 3. Admin-only RPC: push a verified build to ALL normal user accounts & devices
create or replace function public.uchat_admin_push_update_for_all(
  p_build_number integer,
  p_version_name text default '',
  p_release_notes text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_build integer := greatest(coalesce(p_build_number, 0), 0);
  v_ver text := left(trim(coalesce(p_version_name, '')), 40);
  v_notes text := left(trim(coalesce(p_release_notes, '')), 1000);
  v_now timestamptz := now();
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can push updates for all users.';
  end if;

  if v_build <= 0 then
    raise exception 'Please provide a valid build number greater than 0.';
  end if;

  insert into public.app_releases (
    id, version_name, build_number, file_name, file_size_bytes,
    download_url, storage_path, release_notes, uploaded_by, updated_at
  )
  values (
    'public_rollout',
    coalesce(nullif(v_ver, ''), 'Build #' || v_build::text),
    v_build,
    'uchat-build-' || v_build::text || '.apk',
    0,
    'https://uchatsocial.pages.dev',
    'rollout/public',
    v_notes,
    v_uid,
    v_now
  )
  on conflict (id) do update
    set version_name = excluded.version_name,
        build_number = excluded.build_number,
        file_name = excluded.file_name,
        release_notes = excluded.release_notes,
        uploaded_by = excluded.uploaded_by,
        updated_at = excluded.updated_at;

  return jsonb_build_object(
    'build_number', v_build,
    'version_name', coalesce(nullif(v_ver, ''), 'Build #' || v_build::text),
    'release_notes', v_notes,
    'updated_at', v_now
  );
end;
$fn$;

grant execute on function public.uchat_admin_push_update_for_all(integer, text, text) to anon, authenticated;
