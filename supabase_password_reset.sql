-- ============================================================================
-- UChat NON-DESTRUCTIVE UPDATE: FORGOT PASSWORD (BREVO EMAIL OTP)
-- ============================================================================
-- Safe to run on your live database: does NOT delete any accounts or chats.
-- Uses the same Brevo secrets already configured for `send-signup-otp`.
-- Security:
--   - Requires BOTH username AND verified linked email to match.
--   - Prevents account enumeration (returns generic response on mismatch).
--   - Stores ONLY SHA-256 hashes (never plaintext OTPs or reset tokens).
--   - Enforces 10m expiry, 60s resend cooldown, 5 sends/hr, 5 wrong guesses.
--   - Invalidates ALL existing sessions when password is changed.
--   - Accounts without a linked email (e.g. unlinked admin) cannot be reset here.
-- ============================================================================

create extension if not exists pgcrypto;

create table if not exists public.password_reset_otps (
  user_id text primary key references public.user_accounts(user_id) on delete cascade,
  username_lower text not null,
  email_lower text not null,
  code_hash text not null,
  expires_at timestamptz not null,
  resend_after timestamptz not null,
  send_window_start timestamptz not null default now(),
  send_count_in_window integer not null default 1,
  attempts integer not null default 0,
  verified_at timestamptz,
  reset_token_hash text,
  token_expires_at timestamptz,
  consumed_at timestamptz,
  updated_at timestamptz not null default now()
);

alter table public.password_reset_otps enable row level security;
revoke all on public.password_reset_otps from anon, authenticated;

-- 1. Service-role-only helper called by the `send-signup-otp` Edge Function (purpose = 'reset')
create or replace function public.uchat_issue_password_reset_otp_hash(
  p_username text,
  p_email text,
  p_code_hash text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_email text := lower(trim(coalesce(p_email, '')));
  v_hash text := trim(coalesce(p_code_hash, ''));
  v_now timestamptz := now();
  v_account public.user_accounts%rowtype;
  v_existing public.password_reset_otps%rowtype;
  v_window_start timestamptz;
  v_send_count integer;
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Please enter a valid @username.';
  end if;
  if v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'Please enter a valid email address.';
  end if;
  if length(v_hash) <> 64 then
    raise exception 'Invalid OTP hash.';
  end if;

  select * into v_account
  from public.user_accounts
  where username_lower = v_username
    and email_lower = v_email
    and coalesce(email_verified, false) = true
  limit 1;

  -- Generic non-enumerating response if username/email pair does not match
  if not found then
    return jsonb_build_object(
      'matched', false,
      'cooldown_seconds', 60,
      'expires_in_seconds', 600
    );
  end if;

  select * into v_existing
  from public.password_reset_otps
  where user_id = v_account.user_id
  for update;

  if found then
    if v_existing.resend_after > v_now then
      raise exception 'Please wait % seconds before requesting another code.',
        greatest(1, ceil(extract(epoch from (v_existing.resend_after - v_now)))::int);
    end if;

    if v_existing.send_window_start > v_now - interval '1 hour' then
      if v_existing.send_count_in_window >= 5 then
        raise exception 'Too many reset codes requested. Please try again in an hour.';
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

  insert into public.password_reset_otps (
    user_id, username_lower, email_lower, code_hash, expires_at, resend_after,
    send_window_start, send_count_in_window,
    attempts, verified_at, reset_token_hash, token_expires_at,
    consumed_at, updated_at
  ) values (
    v_account.user_id, v_username, v_email, v_hash, v_now + interval '10 minutes', v_now + interval '60 seconds',
    v_window_start, v_send_count,
    0, null, null, null,
    null, v_now
  )
  on conflict (user_id) do update
    set username_lower = excluded.username_lower,
        email_lower = excluded.email_lower,
        code_hash = excluded.code_hash,
        expires_at = excluded.expires_at,
        resend_after = excluded.resend_after,
        send_window_start = excluded.send_window_start,
        send_count_in_window = excluded.send_count_in_window,
        attempts = 0,
        verified_at = null,
        reset_token_hash = null,
        token_expires_at = null,
        consumed_at = null,
        updated_at = v_now;

  return jsonb_build_object(
    'matched', true,
    'cooldown_seconds', 60,
    'expires_in_seconds', 600
  );
end;
$$;

revoke all on function public.uchat_issue_password_reset_otp_hash(text, text, text) from public, anon, authenticated;
grant execute on function public.uchat_issue_password_reset_otp_hash(text, text, text) to service_role;

-- Service-role-only rollback if Brevo HTTP delivery fails
create or replace function public.uchat_cancel_password_reset_otp(
  p_username text,
  p_email text,
  p_code_hash text
)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
  delete from public.password_reset_otps
  where username_lower = lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')))
    and email_lower = lower(trim(coalesce(p_email, '')))
    and code_hash = trim(coalesce(p_code_hash, ''));
end;
$$;

revoke all on function public.uchat_cancel_password_reset_otp(text, text, text) from public, anon, authenticated;
grant execute on function public.uchat_cancel_password_reset_otp(text, text, text) to service_role;

-- 2. Public RPC: Verify 6-digit password reset code & return one-time reset token (valid 15 min)
create or replace function public.uchat_verify_password_reset_otp(
  p_username text,
  p_email text,
  p_code text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_email text := lower(trim(coalesce(p_email, '')));
  v_code text := trim(coalesce(p_code, ''));
  v_now timestamptz := now();
  v_row public.password_reset_otps%rowtype;
  v_expected_hash text;
  v_raw_token text;
  v_token_hash text;
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Please enter a valid @username.';
  end if;
  if v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'Please enter a valid email address.';
  end if;
  if v_code !~ '^[0-9]{6}$' then
    raise exception 'Please enter the 6-digit verification code.';
  end if;

  select * into v_row
  from public.password_reset_otps
  where username_lower = v_username
    and email_lower = v_email
  for update;

  if not found then
    raise exception 'Invalid or expired verification code. Please check your details and try again.';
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

  v_expected_hash := encode(digest(convert_to(v_username || ':' || v_email || ':' || v_code, 'UTF8'), 'sha256'), 'hex');
  if v_expected_hash <> v_row.code_hash then
    update public.password_reset_otps
      set attempts = attempts + 1,
          updated_at = v_now
      where user_id = v_row.user_id;
    raise exception 'Incorrect verification code. Please check your email and try again.';
  end if;

  v_raw_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_raw_token, 'UTF8'), 'sha256'), 'hex');

  update public.password_reset_otps
    set verified_at = v_now,
        reset_token_hash = v_token_hash,
        token_expires_at = v_now + interval '15 minutes',
        updated_at = v_now
    where user_id = v_row.user_id;

  return jsonb_build_object(
    'verified', true,
    'reset_token', v_raw_token
  );
end;
$$;

grant execute on function public.uchat_verify_password_reset_otp(text, text, text) to anon, authenticated;

-- 3. Public RPC: Set new password using the one-time reset token & revoke all old sessions
create or replace function public.uchat_reset_password_with_token(
  p_username text,
  p_email text,
  p_reset_token text,
  p_new_password text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_email text := lower(trim(coalesce(p_email, '')));
  v_raw_token text := trim(coalesce(p_reset_token, ''));
  v_new_password text := coalesce(p_new_password, '');
  v_token_hash text;
  v_now timestamptz := now();
  v_row public.password_reset_otps%rowtype;
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' or v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'Invalid account details.';
  end if;
  if v_raw_token = '' then
    raise exception 'Please verify your email code first.';
  end if;
  if length(v_new_password) < 6 or length(v_new_password) > 128 then
    raise exception 'Password must be between 6 and 128 characters.';
  end if;

  v_token_hash := encode(digest(convert_to(v_raw_token, 'UTF8'), 'sha256'), 'hex');
  select * into v_row
  from public.password_reset_otps
  where username_lower = v_username
    and email_lower = v_email
  for update;

  if not found
     or v_row.verified_at is null
     or v_row.consumed_at is not null
     or v_row.reset_token_hash is distinct from v_token_hash
     or v_row.token_expires_at is null
     or v_row.token_expires_at < v_now then
    raise exception 'Your password reset session has expired. Please request a new code.';
  end if;

  update public.user_accounts
    set password_hash = crypt(v_new_password, gen_salt('bf', 10))
    where user_id = v_row.user_id
      and username_lower = v_username
      and email_lower = v_email;

  if not found then
    raise exception 'Account could not be updated. Please contact support.';
  end if;

  update public.password_reset_otps
    set consumed_at = v_now,
        updated_at = v_now
    where user_id = v_row.user_id;

  -- Log out all existing devices/sessions for account security
  delete from public.user_sessions
  where user_id = v_row.user_id;

  perform public.uchat_deliver_system_or_privileged_dm(
    'uchat_service_notification',
    v_row.user_id,
    E'🔒 Password Changed\nYour UChat password was just reset via verified email OTP. All previous sessions have been signed out. If this wasn''t you, contact @UChat support immediately.'
  );

  return jsonb_build_object(
    'updated', true,
    'username', v_username
  );
end;
$$;

grant execute on function public.uchat_reset_password_with_token(text, text, text, text) to anon, authenticated;

notify pgrst, 'reload schema';
