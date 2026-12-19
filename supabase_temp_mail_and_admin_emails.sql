-- ============================================================================
-- UChat NON-DESTRUCTIVE UPDATE:
--   1. Block temporary / disposable email domains server-side (table + RPC check)
--   2. Include each member's verified email inside admin-only uchat_admin_list_members()
-- ============================================================================
-- Safe to run on your live database: does NOT delete any accounts or chats.
-- ============================================================================

-- 1. Server-only table of blocked disposable / temp email domains
create table if not exists public.blocked_email_domains (
  domain text primary key,
  reason text not null default 'disposable',
  created_at timestamptz not null default now()
);

alter table public.blocked_email_domains enable row level security;
revoke all on public.blocked_email_domains from anon, authenticated;

insert into public.blocked_email_domains (domain, reason) values
  ('10minutemail.com', 'disposable'), ('10minutemail.net', 'disposable'),
  ('10minutemail.org', 'disposable'), ('10mail.org', 'disposable'),
  ('20minutemail.com', 'disposable'), ('33mail.com', 'disposable'),
  ('anonbox.net', 'disposable'), ('bccto.me', 'disposable'),
  ('burnermail.io', 'disposable'), ('byom.de', 'disposable'),
  ('cock.li', 'disposable'), ('cuvox.de', 'disposable'),
  ('dayrep.com', 'disposable'), ('discard.email', 'disposable'),
  ('discardmail.com', 'disposable'), ('discardmail.de', 'disposable'),
  ('dispostable.com', 'disposable'), ('dodgit.com', 'disposable'),
  ('dropmail.me', 'disposable'), ('einrot.com', 'disposable'),
  ('emailfake.com', 'disposable'), ('emailondeck.com', 'disposable'),
  ('emailtemp.info', 'disposable'), ('emailtemporario.com.br', 'disposable'),
  ('fakemail.net', 'disposable'), ('fakemailgenerator.com', 'disposable'),
  ('fakeinbox.com', 'disposable'), ('fleckens.hu', 'disposable'),
  ('getairmail.com', 'disposable'), ('getnada.com', 'disposable'),
  ('generator.email', 'disposable'), ('grr.la', 'disposable'),
  ('guerrillamail.biz', 'disposable'), ('guerrillamail.com', 'disposable'),
  ('guerrillamail.de', 'disposable'), ('guerrillamail.info', 'disposable'),
  ('guerrillamail.net', 'disposable'), ('guerrillamail.org', 'disposable'),
  ('guerrillamailblock.com', 'disposable'), ('harakirimail.com', 'disposable'),
  ('inboxalias.com', 'disposable'), ('inboxbear.com', 'disposable'),
  ('inboxkitten.com', 'disposable'), ('instantemailaddress.com', 'disposable'),
  ('jetable.org', 'disposable'), ('kasmail.com', 'disposable'),
  ('koszmail.pl', 'disposable'), ('kurzepost.de', 'disposable'),
  ('letthemeatspam.com', 'disposable'), ('mail-temp.com', 'disposable'),
  ('mailcatch.com', 'disposable'), ('maildrop.cc', 'disposable'),
  ('mailexpire.com', 'disposable'), ('mailforspam.com', 'disposable'),
  ('mailinator.com', 'disposable'), ('mailinator.net', 'disposable'),
  ('mailinator.org', 'disposable'), ('mailinator2.com', 'disposable'),
  ('mailismagic.com', 'disposable'), ('mailmate.com', 'disposable'),
  ('mailmetrash.com', 'disposable'), ('mailmoat.com', 'disposable'),
  ('mailnesia.com', 'disposable'), ('mailnull.com', 'disposable'),
  ('mailsac.com', 'disposable'), ('mailtemp.info', 'disposable'),
  ('mailtothis.com', 'disposable'), ('meltmail.com', 'disposable'),
  ('mintemail.com', 'disposable'), ('mohmal.com', 'disposable'),
  ('mt2014.com', 'disposable'), ('mt2015.com', 'disposable'),
  ('mytemp.email', 'disposable'), ('mytempemail.com', 'disposable'),
  ('mytrashmail.com', 'disposable'), ('nada.email', 'disposable'),
  ('nada.ltd', 'disposable'), ('nospam.ze.tc', 'disposable'),
  ('nospamfor.us', 'disposable'), ('nowmymail.com', 'disposable'),
  ('objectmail.com', 'disposable'), ('one-time.email', 'disposable'),
  ('onewaymail.com', 'disposable'), ('opayq.com', 'disposable'),
  ('ownmail.net', 'disposable'), ('pookmail.com', 'disposable'),
  ('proxymail.eu', 'disposable'), ('putthisinyourspamdatabase.com', 'disposable'),
  ('quickinbox.com', 'disposable'), ('rcpt.at', 'disposable'),
  ('rhyta.com', 'disposable'), ('sharklasers.com', 'disposable'),
  ('shiftmail.com', 'disposable'), ('spam4.me', 'disposable'),
  ('spamavert.com', 'disposable'), ('spambob.com', 'disposable'),
  ('spambog.com', 'disposable'), ('spambog.de', 'disposable'),
  ('spambox.us', 'disposable'), ('spamex.com', 'disposable'),
  ('spamfree24.org', 'disposable'), ('spamgourmet.com', 'disposable'),
  ('spamherelots.com', 'disposable'), ('spamhole.com', 'disposable'),
  ('spaml.com', 'disposable'), ('spaml.de', 'disposable'),
  ('spamobox.com', 'disposable'), ('spamspot.com', 'disposable'),
  ('spamthis.co.uk', 'disposable'), ('superrito.com', 'disposable'),
  ('teleworm.us', 'disposable'), ('temp-mail.io', 'disposable'),
  ('temp-mail.org', 'disposable'), ('temp-mail.ru', 'disposable'),
  ('temp.email', 'disposable'), ('tempail.com', 'disposable'),
  ('tempalias.com', 'disposable'), ('tempemail.biz', 'disposable'),
  ('tempemail.co.za', 'disposable'), ('tempemail.com', 'disposable'),
  ('tempemail.net', 'disposable'), ('tempinbox.co.uk', 'disposable'),
  ('tempinbox.com', 'disposable'), ('tempmail.de', 'disposable'),
  ('tempmail.email', 'disposable'), ('tempmail.io', 'disposable'),
  ('tempmail.it', 'disposable'), ('tempmail.net', 'disposable'),
  ('tempmail.org', 'disposable'), ('tempmail.plus', 'disposable'),
  ('tempmailaddress.com', 'disposable'), ('tempmailo.com', 'disposable'),
  ('tempr.email', 'disposable'), ('temporaryemail.net', 'disposable'),
  ('temporaryforwarding.com', 'disposable'), ('temporaryinbox.com', 'disposable'),
  ('temporarymailaddress.com', 'disposable'), ('throwaway.email', 'disposable'),
  ('throwawayemailaddress.com', 'disposable'), ('throwawaymail.com', 'disposable'),
  ('tmail.ws', 'disposable'), ('tmpmail.net', 'disposable'),
  ('tmpmail.org', 'disposable'), ('trash-mail.at', 'disposable'),
  ('trash-mail.com', 'disposable'), ('trash-mail.de', 'disposable'),
  ('trashmail.at', 'disposable'), ('trashmail.com', 'disposable'),
  ('trashmail.de', 'disposable'), ('trashmail.io', 'disposable'),
  ('trashmail.me', 'disposable'), ('trashmail.net', 'disposable'),
  ('trashmail.org', 'disposable'), ('trashmail.ws', 'disposable'),
  ('trashmailer.com', 'disposable'), ('trashymail.com', 'disposable'),
  ('wegwerfmail.de', 'disposable'), ('wegwerfmail.net', 'disposable'),
  ('wegwerfmail.org', 'disposable'), ('yopmail.com', 'disposable'),
  ('yopmail.fr', 'disposable'), ('yopmail.net', 'disposable'),
  ('yuurok.com', 'disposable'), ('zehnminuten.de', 'disposable'),
  ('zippymail.info', 'disposable')
on conflict (domain) do nothing;

-- 2. Helper: checks exact domain and all parent subdomains (e.g. a.b.mailinator.com)
create or replace function public.uchat_is_blocked_email_domain(p_email text)
returns boolean
language plpgsql
security definer
set search_path = public
as $$
declare
  v_email text := lower(trim(coalesce(p_email, '')));
  v_domain text;
  v_dot_pos integer;
begin
  if position('@' in v_email) = 0 then
    return true;
  end if;
  v_domain := split_part(v_email, '@', 2);
  while v_domain <> '' loop
    if exists (select 1 from public.blocked_email_domains where domain = v_domain) then
      return true;
    end if;
    v_dot_pos := position('.' in v_domain);
    exit when v_dot_pos = 0;
    v_domain := substring(v_domain from v_dot_pos + 1);
  end loop;
  return false;
end;
$$;

revoke all on function public.uchat_is_blocked_email_domain(text) from public, anon, authenticated;
grant execute on function public.uchat_is_blocked_email_domain(text) to service_role;

-- 3. Enforce temp-mail block inside uchat_issue_signup_otp_hash (service_role only)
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
  if public.uchat_is_blocked_email_domain(v_email) then
    raise exception 'Temporary or disposable email addresses are not allowed. Please use a permanent email.';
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

-- 4. Enforce temp-mail block inside uchat_signup as well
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
  if public.uchat_is_blocked_email_domain(v_email) then
    raise exception 'Temporary or disposable email addresses are not allowed. Please use a permanent email.';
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

-- 5. Return each user's email inside admin-only uchat_admin_list_members()
--    (emails stay private in public.user_accounts — never exposed on public.profiles)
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
  left join public.user_accounts ua on ua.user_id = p.id;

  return v_result;
end;
$fn$;

grant execute on function public.uchat_admin_list_members() to anon, authenticated;

notify pgrst, 'reload schema';
