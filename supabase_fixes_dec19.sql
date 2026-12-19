-- ============================================================================
-- UChat NON-DESTRUCTIVE FIXES (Dec 19 — SELF-CONTAINED)
--   1. Affiliate accounts accept DMs & replies until they explicitly enable
--      "No one can reply" (no_one_can_reply = true).
--   2. Safe temp-mail block check (creates table/helper if missing so
--      uchat_signup NEVER fails with "function does not exist").
--   3. Remove @username from automated Service Notification welcome message.
-- ============================================================================
-- Safe to run on your live database: does NOT delete any accounts or chats.
-- ============================================================================

-- 0. Ensure temp-mail table & helper exist (non-destructive)
create table if not exists public.blocked_email_domains (
  domain text primary key,
  reason text not null default 'disposable',
  created_at timestamptz not null default now()
);

alter table public.blocked_email_domains enable row level security;
revoke all on public.blocked_email_domains from anon, authenticated;

insert into public.blocked_email_domains (domain, reason) values
  ('10minutemail.com', 'disposable'), ('10minutemail.net', 'disposable'),
  ('10mail.org', 'disposable'), ('20minutemail.com', 'disposable'),
  ('burnermail.io', 'disposable'), ('discard.email', 'disposable'),
  ('dispostable.com', 'disposable'), ('dropmail.me', 'disposable'),
  ('emailfake.com', 'disposable'), ('emailondeck.com', 'disposable'),
  ('fakemail.net', 'disposable'), ('fakeinbox.com', 'disposable'),
  ('getairmail.com', 'disposable'), ('getnada.com', 'disposable'),
  ('grr.la', 'disposable'), ('guerrillamail.com', 'disposable'),
  ('guerrillamail.net', 'disposable'), ('guerrillamail.org', 'disposable'),
  ('inboxkitten.com', 'disposable'), ('maildrop.cc', 'disposable'),
  ('mailinator.com', 'disposable'), ('mailinator.net', 'disposable'),
  ('mailnesia.com', 'disposable'), ('mailsac.com', 'disposable'),
  ('mohmal.com', 'disposable'), ('mytemp.email', 'disposable'),
  ('nada.email', 'disposable'), ('sharklasers.com', 'disposable'),
  ('temp-mail.io', 'disposable'), ('temp-mail.org', 'disposable'),
  ('tempail.com', 'disposable'), ('tempemail.com', 'disposable'),
  ('tempmail.com', 'disposable'), ('tempmail.io', 'disposable'),
  ('tempmail.net', 'disposable'), ('tempmail.org', 'disposable'),
  ('tempmail.plus', 'disposable'), ('tempmailo.com', 'disposable'),
  ('throwaway.email', 'disposable'), ('tmpmail.net', 'disposable'),
  ('tmpmail.org', 'disposable'), ('trashmail.com', 'disposable'),
  ('trashmail.io', 'disposable'), ('yopmail.com', 'disposable'),
  ('yopmail.fr', 'disposable'), ('yopmail.net', 'disposable')
on conflict (domain) do nothing;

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

-- 1. Update message guard trigger so affiliate accounts accept replies unless no_one_can_reply = true
create or replace function public.uchat_enforce_message_no_reply_guard()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_peer_uid text;
  v_peer record;
begin
  if current_setting('uchat.bypass_no_reply_guard', true) = '1' then
    return new;
  end if;

  if new.conversation_id like 'direct_%' then
    foreach v_peer_uid in array coalesce(new.member_uids, '{}'::text[]) loop
      if v_peer_uid <> new.sender_id then
        select id, is_admin, is_affiliate, is_service_account, no_one_can_reply, username_lower
        into v_peer
        from public.profiles
        where id = v_peer_uid
        limit 1;

        if v_peer is not null then
          if coalesce(v_peer.is_service_account, false)
             or v_peer.id = 'uchat_service_notification'
             or coalesce(v_peer.is_admin, false)
             or lower(coalesce(v_peer.username_lower, '')) = 'uchat'
             or coalesce(v_peer.no_one_can_reply, false) then
            raise exception 'You cannot send messages to this account right now';
          end if;
        elsif v_peer_uid = 'uchat_service_notification' or v_peer_uid = 'usr_uchat_admin' then
          raise exception 'You cannot send messages to this official account';
        end if;
      end if;
    end loop;
  end if;

  return new;
end;
$$;

drop trigger if exists trg_messages_enforce_no_reply on public.messages;
create trigger trg_messages_enforce_no_reply
before insert on public.messages
for each row execute function public.uchat_enforce_message_no_reply_guard();

-- 2. Replace uchat_signup cleanly (drops old 3-arg overload if any, checks temp-mail safely, removes @username from welcome DM)
drop function if exists public.uchat_signup(text, text, text);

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
  v_blocked_email boolean := false;
begin
  if v_email !~ '^[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,24}$' then
    raise exception 'A verified email address is required to sign up.';
  end if;

  if to_regprocedure('public.uchat_is_blocked_email_domain(text)') is not null then
    execute 'select public.uchat_is_blocked_email_domain($1)' into v_blocked_email using v_email;
    if coalesce(v_blocked_email, false) then
      raise exception 'Temporary or disposable email addresses are not allowed. Please use a permanent email.';
    end if;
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

  v_welcome_text := E'🎉 Welcome to UChat!\nYour UChat account has been successfully created. You''re all set to connect and chat.\nMade with ❤️ in India 🇮🇳';
  if to_regprocedure('public.uchat_deliver_system_or_privileged_dm(text, text, text)') is not null then
    perform public.uchat_deliver_system_or_privileged_dm(
      'uchat_service_notification',
      v_user_id,
      v_welcome_text
    );
  end if;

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

-- 3. Remove username from Service Notification profile row if present
update public.profiles
set username = '',
    username_lower = ''
where id = 'uchat_service_notification'
   or coalesce(is_service_account, false) = true;

notify pgrst, 'reload schema';
