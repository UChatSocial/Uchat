-- ============================================================================
-- UChat NON-DESTRUCTIVE UPDATE:
--   1. Return member email, verification status, latest device model, IP address,
--      location/address, last login time, and up to 5 recent devices inside
--      admin-only public.uchat_admin_list_members()
--   2. Add silent public.uchat_record_my_device_context() so brand-new sign-ups
--      immediately save device model, IP address, and location on first session
--      (without sending an extra "New Login Detected" alert)
-- ============================================================================
-- Safe to run on your live database: does NOT delete any accounts or chats.
-- Privacy: emails, IP addresses, device models, and locations remain strictly
-- private and are ONLY returned by the admin-verified SECURITY DEFINER RPC.
-- ============================================================================

-- 1. Ensure expected columns exist on private tables (safe no-ops if present)
alter table if exists public.user_accounts
  add column if not exists email_lower text,
  add column if not exists email_verified boolean not null default false;

alter table if exists public.user_device_logins
  add column if not exists device_name text not null default 'Android Device',
  add column if not exists ip_address text not null default '',
  add column if not exists location text not null default '',
  add column if not exists first_seen_at timestamptz not null default now(),
  add column if not exists last_seen_at timestamptz not null default now();

-- 2. Silent device context recorder for the currently signed-in user (no alert DM)
create or replace function public.uchat_record_my_device_context(
  p_device_id text,
  p_device_name text default '',
  p_ip_address text default '',
  p_location text default ''
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 120);
  v_dev_name text := coalesce(nullif(left(trim(coalesce(p_device_name, '')), 120), ''), 'Android Device');
  v_ip text := left(trim(coalesce(p_ip_address, '')), 64);
  v_loc text := left(trim(coalesce(p_location, '')), 200);
  v_now timestamptz := now();
begin
  if v_uid is null or v_uid = '' then
    raise exception 'Not authenticated.';
  end if;
  if v_dev_id = '' then
    return false;
  end if;

  insert into public.user_device_logins (
    user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at
  ) values (
    v_uid, v_dev_id, v_dev_name, v_ip, v_loc, v_now, v_now
  )
  on conflict (user_id, device_id) do update
    set device_name = case
          when excluded.device_name <> '' then excluded.device_name
          else public.user_device_logins.device_name
        end,
        ip_address = case
          when excluded.ip_address <> '' and lower(excluded.ip_address) <> 'unavailable'
            then excluded.ip_address
          else public.user_device_logins.ip_address
        end,
        location = case
          when excluded.location <> '' and lower(excluded.location) <> 'unavailable'
            then excluded.location
          else public.user_device_logins.location
        end,
        last_seen_at = v_now;

  return true;
end;
$fn$;

grant execute on function public.uchat_record_my_device_context(text, text, text, text) to anon, authenticated;

-- 3. Admin-only member listing including private email + device model, IP, and location
create or replace function public.uchat_admin_list_members()
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_result jsonb;
begin
  perform public.uchat_require_verified_admin();

  select coalesce(
    jsonb_agg(
      jsonb_build_object(
        'id', p.id,
        'username', p.username,
        'username_lower', p.username_lower,
        'display_name', p.display_name,
        'email', coalesce(ua.email_lower, ''),
        'email_verified', coalesce(ua.email_verified, false),
        'device_name', coalesce(dl.device_name, ''),
        'ip_address', coalesce(dl.ip_address, ''),
        'location', coalesce(dl.location, ''),
        'last_login_at', dl.last_seen_at,
        'recent_devices', coalesce(dev_hist.devices, '[]'::jsonb),
        'about', p.about,
        'birthday', coalesce(p.birthday, ''),
        'avatar_url', p.avatar_url,
        'online', p.online,
        'last_seen', p.last_seen,
        'discoverable', p.discoverable,
        'show_last_seen', p.show_last_seen,
        'show_online', p.show_online,
        'show_about', p.show_about,
        'show_profile_photo', coalesce(p.show_profile_photo, true),
        'show_birthday', coalesce(p.show_birthday, true),
        'read_receipts', p.read_receipts,
        'is_admin', (p.is_admin or p.username_lower = 'uchat'),
        'is_affiliate', coalesce(p.is_affiliate, false),
        'is_service_account', coalesce(p.is_service_account, false),
        'no_one_can_reply', coalesce(p.no_one_can_reply, false),
        'is_blocked', p.is_blocked,
        'created_at', p.created_at,
        'updated_at', p.updated_at
      )
      order by
        (p.is_admin or p.username_lower = 'uchat') desc,
        coalesce(p.is_service_account, false) desc,
        coalesce(p.is_affiliate, false) desc,
        p.created_at desc
    ),
    '[]'::jsonb
  ) into v_result
  from public.profiles p
  left join public.user_accounts ua on ua.user_id = p.id
  left join lateral (
    select d.device_name, d.ip_address, d.location, d.last_seen_at
    from public.user_device_logins d
    where d.user_id = p.id
    order by d.last_seen_at desc
    limit 1
  ) dl on true
  left join lateral (
    select jsonb_agg(
      jsonb_build_object(
        'device_name', sub.device_name,
        'ip_address', sub.ip_address,
        'location', sub.location,
        'last_seen_at', sub.last_seen_at
      )
      order by sub.last_seen_at desc
    ) as devices
    from (
      select d2.device_name, d2.ip_address, d2.location, d2.last_seen_at
      from public.user_device_logins d2
      where d2.user_id = p.id
      order by d2.last_seen_at desc
      limit 5
    ) sub
  ) dev_hist on true;

  return v_result;
end;
$fn$;

grant execute on function public.uchat_admin_list_members() to anon, authenticated;

notify pgrst, 'reload schema';
