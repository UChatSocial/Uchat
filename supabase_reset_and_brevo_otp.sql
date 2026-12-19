-- ============================================================================
-- UChat FULL RESET + BREVO EMAIL OTP SIGNUP MIGRATION
-- ============================================================================
-- Run this ONCE in Supabase Dashboard -> SQL Editor.
-- WARNING: This permanently deletes ALL existing accounts, chats, messages,
-- calls, reports, devices, and ALL channels (including old admin & channels),
-- then re-creates ONLY:
--   1. Fresh official admin account: username = uchat  (password = @Pritam2009)
--   2. Automated "Service Notification" system account
-- ============================================================================

create extension if not exists pgcrypto;

-- 1. Add verified email columns to user_accounts
alter table public.user_accounts
  add column if not exists email_lower text;
alter table public.user_accounts
  add column if not exists email_verified boolean not null default false;
alter table public.user_accounts
  add column if not exists email_verified_at timestamptz;

create unique index if not exists idx_user_accounts_email_lower_unique
  on public.user_accounts (email_lower)
  where email_lower is not null and email_lower <> '';

-- 2. Secure server-only OTP storage table (stores ONLY SHA-256 hashes, never plaintext OTPs)
create table if not exists public.email_verification_otps (
  email_lower text primary key,
  code_hash text not null,
  expires_at timestamptz not null,
  resend_after timestamptz not null,
  send_window_start timestamptz not null default now(),
  send_count_in_window integer not null default 1,
  attempts integer not null default 0,
  verified_at timestamptz,
  verification_token_hash text,
  token_expires_at timestamptz,
  consumed_at timestamptz,
  updated_at timestamptz not null default now()
);

alter table public.email_verification_otps enable row level security;
revoke all on public.email_verification_otps from anon, authenticated;

-- 3. Service-role-only helper called by the `send-signup-otp` Edge Function
create or replace function public.uchat_issue_signup_otp_hash(
  p_email text,
  p_code_hash text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_email text := lower(trim(coalesce(p_email, '')));
  v_hash text := trim(coalesce(p_code_hash, ''));
  v_now timestamptz := now();
  v_existing public.email_verification_otps%rowtype;
  v_window_start timestamptz;
  v_send_count integer;
begin
  if v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'Please enter a valid email address.';
  end if;
  if length(v_hash) <> 64 then
    raise exception 'Invalid OTP hash.';
  end if;
  if exists (select 1 from public.user_accounts where email_lower = v_email) then
    raise exception 'An account with this email already exists. Please log in instead.';
  end if;

  select * into v_existing
  from public.email_verification_otps
  where email_lower = v_email
  for update;

  if found then
    if v_existing.resend_after > v_now then
      raise exception 'Please wait % seconds before requesting another code.',
        greatest(1, ceil(extract(epoch from (v_existing.resend_after - v_now)))::int);
    end if;

    if v_existing.send_window_start > v_now - interval '1 hour' then
      if v_existing.send_count_in_window >= 5 then
        raise exception 'Too many verification codes requested. Please try again in an hour.';
      end if;
      v_window_start := v_existing.send_window_start;
      v_send_count := v_existing.send_count_in_window + 1;
    else
      v_window_start := v_now;
      v_send_count := 1;
    end if;
  else
    v_window_start := v_now;
    v_send_count := 1;
  end if;

  insert into public.email_verification_otps (
    email_lower, code_hash, expires_at, resend_after,
    send_window_start, send_count_in_window,
    attempts, verified_at, verification_token_hash, token_expires_at,
    consumed_at, updated_at
  ) values (
    v_email, v_hash, v_now + interval '10 minutes', v_now + interval '60 seconds',
    v_window_start, v_send_count,
    0, null, null, null,
    null, v_now
  )
  on conflict (email_lower) do update
    set code_hash = excluded.code_hash,
        expires_at = excluded.expires_at,
        resend_after = excluded.resend_after,
        send_window_start = excluded.send_window_start,
        send_count_in_window = excluded.send_count_in_window,
        attempts = 0,
        verified_at = null,
        verification_token_hash = null,
        token_expires_at = null,
        consumed_at = null,
        updated_at = v_now;

  return jsonb_build_object(
    'cooldown_seconds', 60,
    'expires_in_seconds', 600
  );
end;
$$;

revoke all on function public.uchat_issue_signup_otp_hash(text, text) from public, anon, authenticated;
grant execute on function public.uchat_issue_signup_otp_hash(text, text) to service_role;

-- Service-role-only rollback if Brevo HTTP delivery fails
create or replace function public.uchat_cancel_signup_otp(
  p_email text,
  p_code_hash text
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  delete from public.email_verification_otps
  where email_lower = lower(trim(coalesce(p_email, '')))
    and code_hash = trim(coalesce(p_code_hash, ''));
end;
$$;

revoke all on function public.uchat_cancel_signup_otp(text, text) from public, anon, authenticated;
grant execute on function public.uchat_cancel_signup_otp(text, text) to service_role;

-- 4. Public RPC: Verify 6-digit OTP & return one-time verification token (valid 15 min)
create or replace function public.uchat_verify_signup_otp(
  p_email text,
  p_code text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_email text := lower(trim(coalesce(p_email, '')));
  v_code text := trim(coalesce(p_code, ''));
  v_now timestamptz := now();
  v_row public.email_verification_otps%rowtype;
  v_expected_hash text;
  v_raw_token text;
  v_token_hash text;
begin
  if v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'Please enter a valid email address.';
  end if;
  if v_code !~ '^[0-9]{6}$' then
    raise exception 'Please enter the 6-digit verification code.';
  end if;

  select * into v_row
  from public.email_verification_otps
  where email_lower = v_email
  for update;

  if not found then
    raise exception 'No active verification code found for this email. Please request a new code.';
  end if;
  if v_row.consumed_at is not null then
    raise exception 'This verification code has already been used. Please request a new code.';
  end if;
  if v_row.expires_at < v_now then
    raise exception 'This verification code has expired. Please request a new code.';
  end if;
  if v_row.attempts >= 5 then
    raise exception 'Too many incorrect attempts. Please request a new verification code.';
  end if;

  v_expected_hash := encode(digest(convert_to(v_email || ':' || v_code, 'UTF8'), 'sha256'), 'hex');
  if v_expected_hash <> v_row.code_hash then
    update public.email_verification_otps
      set attempts = attempts + 1,
          updated_at = v_now
      where email_lower = v_email;
    raise exception 'Incorrect verification code. Please check your email and try again.';
  end if;

  v_raw_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_raw_token, 'UTF8'), 'sha256'), 'hex');

  update public.email_verification_otps
    set verified_at = v_now,
        verification_token_hash = v_token_hash,
        token_expires_at = v_now + interval '15 minutes',
        updated_at = v_now
    where email_lower = v_email;

  return jsonb_build_object(
    'verified', true,
    'email', v_email,
    'verification_token', v_raw_token
  );
end;
$$;

grant execute on function public.uchat_verify_signup_otp(text, text) to anon, authenticated;

-- 5. Replace uchat_signup so email OTP verification is strictly REQUIRED server-side
drop function if exists public.uchat_signup(text, text, text);
drop function if exists public.uchat_signup(text, text, text, text, text);

create or replace function public.uchat_signup(
  p_username text,
  p_display_name text,
  p_password text,
  p_email text,
  p_verification_token text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := trim(coalesce(p_display_name, ''));
  v_password text := coalesce(p_password, '');
  v_email text := lower(trim(coalesce(p_email, '')));
  v_ver_token text := trim(coalesce(p_verification_token, ''));
  v_ver_token_hash text;
  v_otp public.email_verification_otps%rowtype;
  v_user_id text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_welcome_text text;
begin
  if v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'A verified email address is required to sign up.';
  end if;
  if v_ver_token = '' then
    raise exception 'Please verify your email address first.';
  end if;
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;
  if length(v_display_name) < 1 or length(v_display_name) > 60 then
    raise exception 'Display name must be between 1 and 60 characters.';
  end if;
  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Password must be at least 6 characters.';
  end if;

  -- Atomically validate & consume the one-time email verification token
  v_ver_token_hash := encode(digest(convert_to(v_ver_token, 'UTF8'), 'sha256'), 'hex');
  select * into v_otp
  from public.email_verification_otps
  where email_lower = v_email
  for update;

  if not found
     or v_otp.verified_at is null
     or v_otp.consumed_at is not null
     or v_otp.verification_token_hash is distinct from v_ver_token_hash
     or v_otp.token_expires_at is null
     or v_otp.token_expires_at < v_now then
    raise exception 'Your email verification has expired. Please verify your email again.';
  end if;

  if exists (select 1 from public.user_accounts where email_lower = v_email) then
    raise exception 'An account with this email already exists. Please log in instead.';
  end if;
  if exists (select 1 from public.reserved_usernames where username_lower = v_username) then
    raise exception 'Username @% is not available.', v_username;
  end if;
  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username) then
    raise exception 'Username @% is not available. Pick another or switch to Log In.', v_username;
  end if;

  v_user_id := 'usr_' || encode(gen_random_bytes(12), 'hex');
  insert into public.user_accounts (
    user_id, username_lower, password_hash, email_lower, email_verified, email_verified_at, created_at
  ) values (
    v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_email, true, v_now, v_now
  );

  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, online, last_seen, created_at, updated_at
  ) values (
    v_user_id, v_username, v_username, v_display_name, lower(v_display_name),
    'Hey there! I am using UChat.', true, v_now, v_now, v_now
  );

  insert into public.user_settings (user_id, created_at, updated_at)
  values (v_user_id, v_now, v_now)
  on conflict (user_id) do nothing;

  update public.email_verification_otps
    set consumed_at = v_now,
        updated_at = v_now
    where email_lower = v_email;

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, expires_at, created_at)
  values (v_token_hash, v_user_id, v_now + interval '90 days', v_now);

  v_welcome_text := E'🎉 Welcome to UChat!\nYour UChat account has been successfully created with this username @'
    || v_username
    || E' . You''re all set to connect and chat.\nMade with ❤️ in India 🇮🇳';
  perform public.uchat_deliver_system_or_privileged_dm(
    'uchat_service_notification',
    v_user_id,
    v_welcome_text
  );

  return jsonb_build_object(
    'user_id', v_user_id,
    'username', v_username,
    'display_name', v_display_name,
    'session_token', v_token,
    'welcome_sent', true
  );
end;
$$;

grant execute on function public.uchat_signup(text, text, text, text, text) to anon, authenticated;

-- 6. COMPLETE WIPE OF ALL ACCOUNTS, CHANNELS, CHATS, CALLS, SESSIONS & OTPs
--    (Preserves app_seasonal_ui & admin_config passcode)
do $full_wipe$
declare
  v_now timestamptz := now();
  v_admin_uid text := 'usr_uchat_admin';
begin
  perform set_config('uchat.bypass_admin_guard', '1', true);
  perform set_config('uchat.bypass_no_reply_guard', '1', true);

  -- Delete dependent data first
  delete from public.call_ice_candidates;
  delete from public.calls;
  delete from public.messages;
  delete from public.chat_prefs;
  delete from public.conversations;
  delete from public.channel_posts;
  delete from public.followed_channels;
  delete from public.channels;
  delete from public.reports;
  delete from public.contacts;
  delete from public.blocked_users;
  delete from public.history_sync_batches;
  delete from public.qr_link_requests;
  delete from public.user_device_logins;
  delete from public.user_settings;
  delete from public.user_sessions;
  delete from public.tester_accounts;
  delete from public.reserved_usernames;
  delete from public.email_verification_otps;
  delete from public.profiles;
  delete from public.user_accounts;

  -- Re-seed fresh official @UChat admin account
  insert into public.user_accounts (
    user_id, username_lower, password_hash, email_lower, email_verified, email_verified_at, created_at
  ) values (
    v_admin_uid, 'uchat', crypt('@Pritam2009', gen_salt('bf', 10)), null, true, v_now, v_now
  );

  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, online, last_seen, is_admin, is_affiliate, is_service_account,
    no_one_can_reply, is_blocked, discoverable, created_at, updated_at
  ) values (
    v_admin_uid, 'UChat', 'uchat', 'UChat', 'uchat',
    'Official UChat Administration', false, v_now, true, false, false,
    false, false, true, v_now, v_now
  );

  insert into public.user_settings (user_id, created_at, updated_at)
  values (v_admin_uid, v_now, v_now);

  -- Re-seed automated Service Notification account (for Welcome & New Login alerts)
  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, avatar_url, online, last_seen,
    show_last_seen, show_online, show_about, read_receipts, discoverable,
    is_admin, is_affiliate, is_service_account, no_one_can_reply, is_blocked,
    created_at, updated_at
  ) values (
    'uchat_service_notification', '', '', 'Service Notification', 'service notification',
    'Official automated notifications and security alerts from UChat.',
    'uchat://service_logo', false, v_now,
    false, false, true, false, false,
    false, false, true, true, false,
    v_now, v_now
  );
end $full_wipe$;

notify pgrst, 'reload schema';
