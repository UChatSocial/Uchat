create extension if not exists pgcrypto;

do $mig$
begin
  if exists (
    select 1 from information_schema.columns
    where table_schema = 'public' and table_name = 'profiles'
      and column_name = 'id' and data_type = 'uuid'
  ) then
    drop table if exists
      public.reports, public.call_ice_candidates, public.calls,
      public.followed_channels, public.channel_posts, public.channels,
      public.messages, public.chat_prefs, public.conversations,
      public.blocked_users, public.contacts, public.user_settings, public.profiles
    cascade;
  end if;
end $mig$;

create table if not exists public.user_accounts (
  user_id text primary key,
  username_lower text not null unique,
  password_hash text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.user_sessions (
  token_hash text primary key,
  user_id text not null references public.user_accounts(user_id) on delete cascade,
  expires_at timestamptz not null,
  created_at timestamptz not null default now()
);
create index if not exists idx_user_sessions_user on public.user_sessions (user_id);

create table if not exists public.profiles (
  id text primary key,
  username text not null,
  username_lower text not null unique,
  display_name text not null,
  display_name_lower text not null,
  about text not null default 'Hey there! I am using UChat.',
  avatar_url text,
  online boolean not null default false,
  last_seen timestamptz not null default now(),
  show_last_seen boolean not null default true,
  show_online boolean not null default true,
  show_about boolean not null default true,
  read_receipts boolean not null default true,
  discoverable boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create or replace function public.sync_account_username()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
begin
  if new.username_lower is distinct from old.username_lower then
    update public.user_accounts set username_lower = new.username_lower where user_id = new.id;
  end if;
  return new;
end;
$fn$;

drop trigger if exists trg_sync_account_username on public.profiles;
create trigger trg_sync_account_username
after update of username_lower on public.profiles
for each row execute function public.sync_account_username();

create table if not exists public.user_settings (
  user_id text primary key,
  accent_hex text not null default '#25D366',
  wallpaper_style text not null default 'doodle',
  font_scale double precision not null default 1.0,
  msg_notif boolean not null default true,
  group_notif boolean not null default true,
  call_notif boolean not null default true,
  sound_enabled boolean not null default true,
  ringtone_name text not null default 'Default Ringtone',
  ringtone_uri text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.contacts (
  owner_id text not null,
  contact_uid text not null,
  username text not null,
  display_name text not null,
  avatar_url text,
  created_at timestamptz not null default now(),
  primary key (owner_id, contact_uid)
);

create table if not exists public.blocked_users (
  owner_id text not null,
  blocked_uid text not null,
  username text not null,
  display_name text not null,
  created_at timestamptz not null default now(),
  primary key (owner_id, blocked_uid)
);

create table if not exists public.conversations (
  id text primary key,
  kind text not null default 'direct',
  member_uids text[] not null default '{}',
  admin_uids text[] not null default '{}',
  title text not null default '',
  description text not null default '',
  avatar_url text,
  member_names jsonb not null default '{}'::jsonb,
  member_usernames jsonb not null default '{}'::jsonb,
  last_message_text text not null default '',
  last_message_type text not null default 'text',
  last_message_sender_id text not null default '',
  last_message_at timestamptz not null default now(),
  typing_uid text,
  typing_at timestamptz,
  created_by text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists idx_conversations_members on public.conversations using gin (member_uids);

create table if not exists public.chat_prefs (
  owner_id text not null,
  conversation_id text not null references public.conversations(id) on delete cascade,
  pinned boolean not null default false,
  archived boolean not null default false,
  muted boolean not null default false,
  hidden boolean not null default false,
  unread_count bigint not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  primary key (owner_id, conversation_id)
);

create table if not exists public.messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id text not null references public.conversations(id) on delete cascade,
  sender_id text not null,
  sender_name text not null default 'UChat User',
  member_uids text[] not null default '{}',
  message_type text not null default 'text',
  text text not null default '',
  media_url text,
  media_name text,
  media_duration_sec bigint,
  waveform bigint[],
  latitude double precision,
  longitude double precision,
  contact_name text,
  contact_username text,
  reply_to_id text,
  reply_to_text text,
  reply_to_sender text,
  forwarded boolean not null default false,
  edited boolean not null default false,
  deleted boolean not null default false,
  delivered_to text[] not null default '{}',
  read_by text[] not null default '{}',
  starred_by text[] not null default '{}',
  reactions jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists idx_messages_conversation on public.messages (conversation_id, created_at);

create table if not exists public.channels (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  description text not null default '',
  owner_id text not null,
  owner_name text not null default 'UChat Creator',
  avatar_url text,
  follower_count bigint not null default 1,
  discoverable boolean not null default true,
  last_post_text text not null default '',
  last_post_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.channel_posts (
  id uuid primary key default gen_random_uuid(),
  channel_id uuid not null references public.channels(id) on delete cascade,
  author_id text not null,
  author_name text not null default 'Channel Admin',
  post_type text not null default 'text',
  text text not null default '',
  media_url text,
  reactions jsonb not null default '{}'::jsonb,
  discoverable boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists idx_channel_posts_channel on public.channel_posts (channel_id, created_at desc);

create table if not exists public.followed_channels (
  owner_id text not null,
  channel_id uuid not null references public.channels(id) on delete cascade,
  channel_name text not null default '',
  created_at timestamptz not null default now(),
  primary key (owner_id, channel_id)
);

create table if not exists public.calls (
  id uuid primary key default gen_random_uuid(),
  caller_id text not null,
  caller_name text not null default '',
  caller_username text not null default '',
  callee_id text not null,
  callee_name text not null default '',
  callee_username text not null default '',
  participant_uids text[] not null default '{}',
  call_type text not null default 'audio',
  status text not null default 'ringing',
  sdp_offer text,
  sdp_answer text,
  duration_sec bigint not null default 0,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create index if not exists idx_calls_participants on public.calls using gin (participant_uids);

create table if not exists public.call_ice_candidates (
  id uuid primary key default gen_random_uuid(),
  call_id uuid not null references public.calls(id) on delete cascade,
  sender_id text not null,
  participant_uids text[] not null default '{}',
  candidate text not null,
  sdp_mid text not null default '',
  sdp_mline_index bigint not null default 0,
  created_at timestamptz not null default now()
);
create index if not exists idx_ice_candidates_call on public.call_ice_candidates (call_id, created_at);

create table if not exists public.reports (
  id uuid primary key default gen_random_uuid(),
  reporter_id text not null,
  target_uid text,
  category text not null default 'general',
  details text not null,
  status text not null default 'open',
  created_at timestamptz not null default now()
);
alter table public.reports add column if not exists status text not null default 'open';

create or replace function public.uchat_uid()
returns text
language sql
stable
security definer
set search_path = public, extensions
as $fn$
  select s.user_id
  from public.user_sessions s
  where s.token_hash = encode(
    digest(
      convert_to(
        coalesce(nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', ''), ''),
        'UTF8'
      ),
      'sha256'
    ),
    'hex'
  )
    and s.expires_at > now()
  limit 1;
$fn$;

create or replace function public.uchat_username_available(p_username text)
returns boolean
language sql
stable
security definer
set search_path = public
as $fn$
  select
    lower(trim(coalesce(p_username, ''))) ~ '^[a-z0-9_]{3,24}$'
    and not exists (select 1 from public.user_accounts where username_lower = lower(trim(coalesce(p_username, ''))))
    and not exists (select 1 from public.profiles where username_lower = lower(trim(coalesce(p_username, ''))));
$fn$;

create or replace function public.uchat_signup(p_username text, p_display_name text, p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := trim(coalesce(p_display_name, ''));
  v_password text := coalesce(p_password, '');
  v_user_id text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;
  if length(v_display_name) < 1 or length(v_display_name) > 60 then
    raise exception 'Display name must be between 1 and 60 characters.';
  end if;
  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Password must be at least 6 characters.';
  end if;
  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username) then
    raise exception 'Username @% is already taken. Pick another or switch to Sign In.', v_username;
  end if;

  v_user_id := 'usr_' || encode(gen_random_bytes(12), 'hex');
  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_now);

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

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, expires_at, created_at)
  values (v_token_hash, v_user_id, v_now + interval '90 days', v_now);

  return jsonb_build_object(
    'user_id', v_user_id,
    'username', v_username,
    'display_name', v_display_name,
    'session_token', v_token
  );
end;
$fn$;

create or replace function public.uchat_signin(p_username text, p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_password text := coalesce(p_password, '');
  v_account record;
  v_display_name text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
begin
  if v_username = '' or v_password = '' then
    raise exception 'Please enter both your @username and password.';
  end if;

  select user_id, username_lower, password_hash into v_account
  from public.user_accounts where username_lower = v_username limit 1;

  if v_account is null or v_account.password_hash <> crypt(v_password, v_account.password_hash) then
    raise exception 'Invalid @username or password.';
  end if;

  delete from public.user_sessions where user_id = v_account.user_id and expires_at <= v_now;

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, expires_at, created_at)
  values (v_token_hash, v_account.user_id, v_now + interval '90 days', v_now);

  select display_name into v_display_name from public.profiles where id = v_account.user_id limit 1;

  return jsonb_build_object(
    'user_id', v_account.user_id,
    'username', v_account.username_lower,
    'display_name', coalesce(v_display_name, v_account.username_lower),
    'session_token', v_token
  );
end;
$fn$;

create or replace function public.uchat_signout()
returns void
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_token text := nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', '');
  v_hash text;
  v_uid text;
begin
  if v_token is null then return; end if;
  v_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  delete from public.user_sessions where token_hash = v_hash returning user_id into v_uid;
  if v_uid is not null then
    update public.profiles set online = false, last_seen = now(), updated_at = now() where id = v_uid;
  end if;
end;
$fn$;

create or replace function public.uchat_validate_session()
returns text
language sql
stable
security definer
set search_path = public, extensions
as $fn$
  select public.uchat_uid();
$fn$;

alter table public.user_accounts enable row level security;
alter table public.user_sessions enable row level security;
alter table public.profiles enable row level security;
alter table public.user_settings enable row level security;
alter table public.contacts enable row level security;
alter table public.blocked_users enable row level security;
alter table public.conversations enable row level security;
alter table public.chat_prefs enable row level security;
alter table public.messages enable row level security;
alter table public.channels enable row level security;
alter table public.channel_posts enable row level security;
alter table public.followed_channels enable row level security;
alter table public.calls enable row level security;
alter table public.call_ice_candidates enable row level security;
alter table public.reports enable row level security;

drop policy if exists "profiles_select_authenticated" on public.profiles;
create policy "profiles_select_authenticated" on public.profiles
  for select to anon, authenticated using (public.uchat_uid() is not null);
drop policy if exists "profiles_insert_own" on public.profiles;
create policy "profiles_insert_own" on public.profiles
  for insert to anon, authenticated with check (public.uchat_uid() = id);
drop policy if exists "profiles_update_own" on public.profiles;
create policy "profiles_update_own" on public.profiles
  for update to anon, authenticated using (public.uchat_uid() = id) with check (public.uchat_uid() = id);

drop policy if exists "user_settings_own" on public.user_settings;
create policy "user_settings_own" on public.user_settings
  for all to anon, authenticated using (public.uchat_uid() = user_id) with check (public.uchat_uid() = user_id);

drop policy if exists "contacts_own" on public.contacts;
create policy "contacts_own" on public.contacts
  for all to anon, authenticated using (public.uchat_uid() = owner_id) with check (public.uchat_uid() = owner_id);

drop policy if exists "blocked_own" on public.blocked_users;
create policy "blocked_own" on public.blocked_users
  for all to anon, authenticated using (public.uchat_uid() = owner_id) with check (public.uchat_uid() = owner_id);

drop policy if exists "conversations_select_member" on public.conversations;
create policy "conversations_select_member" on public.conversations
  for select to anon, authenticated using (public.uchat_uid() = any(member_uids));
drop policy if exists "conversations_insert_member" on public.conversations;
create policy "conversations_insert_member" on public.conversations
  for insert to anon, authenticated with check (public.uchat_uid() = created_by and public.uchat_uid() = any(member_uids));
drop policy if exists "conversations_update_member" on public.conversations;
create policy "conversations_update_member" on public.conversations
  for update to anon, authenticated using (public.uchat_uid() = any(member_uids)) with check (public.uchat_uid() = any(member_uids));

drop policy if exists "chat_prefs_own" on public.chat_prefs;
create policy "chat_prefs_own" on public.chat_prefs
  for all to anon, authenticated using (public.uchat_uid() = owner_id) with check (public.uchat_uid() = owner_id);

drop policy if exists "messages_select_member" on public.messages;
create policy "messages_select_member" on public.messages
  for select to anon, authenticated using (public.uchat_uid() = any(member_uids));
drop policy if exists "messages_insert_member" on public.messages;
create policy "messages_insert_member" on public.messages
  for insert to anon, authenticated with check (public.uchat_uid() = sender_id and public.uchat_uid() = any(member_uids));
drop policy if exists "messages_update_member" on public.messages;
create policy "messages_update_member" on public.messages
  for update to anon, authenticated using (public.uchat_uid() = any(member_uids)) with check (public.uchat_uid() = any(member_uids));
drop policy if exists "messages_delete_sender" on public.messages;
create policy "messages_delete_sender" on public.messages
  for delete to anon, authenticated using (public.uchat_uid() = sender_id);

drop policy if exists "channels_select_public" on public.channels;
create policy "channels_select_public" on public.channels
  for select to anon, authenticated using (public.uchat_uid() is not null and (discoverable = true or public.uchat_uid() = owner_id));
drop policy if exists "channels_insert_owner" on public.channels;
create policy "channels_insert_owner" on public.channels
  for insert to anon, authenticated with check (public.uchat_uid() = owner_id);
drop policy if exists "channels_update_authenticated" on public.channels;
create policy "channels_update_authenticated" on public.channels
  for update to anon, authenticated using (public.uchat_uid() is not null) with check (public.uchat_uid() is not null);

drop policy if exists "channel_posts_select_public" on public.channel_posts;
create policy "channel_posts_select_public" on public.channel_posts
  for select to anon, authenticated using (public.uchat_uid() is not null and (discoverable = true or public.uchat_uid() = author_id));
drop policy if exists "channel_posts_insert_author" on public.channel_posts;
create policy "channel_posts_insert_author" on public.channel_posts
  for insert to anon, authenticated with check (public.uchat_uid() = author_id);
drop policy if exists "channel_posts_update_authenticated" on public.channel_posts;
create policy "channel_posts_update_authenticated" on public.channel_posts
  for update to anon, authenticated using (public.uchat_uid() is not null) with check (public.uchat_uid() is not null);

drop policy if exists "followed_channels_own" on public.followed_channels;
create policy "followed_channels_own" on public.followed_channels
  for all to anon, authenticated using (public.uchat_uid() = owner_id) with check (public.uchat_uid() = owner_id);

drop policy if exists "calls_select_participant" on public.calls;
create policy "calls_select_participant" on public.calls
  for select to anon, authenticated using (public.uchat_uid() = any(participant_uids));
drop policy if exists "calls_insert_caller" on public.calls;
create policy "calls_insert_caller" on public.calls
  for insert to anon, authenticated with check (public.uchat_uid() = caller_id and public.uchat_uid() = any(participant_uids));
drop policy if exists "calls_update_participant" on public.calls;
create policy "calls_update_participant" on public.calls
  for update to anon, authenticated using (public.uchat_uid() = any(participant_uids)) with check (public.uchat_uid() = any(participant_uids));
drop policy if exists "calls_delete_participant" on public.calls;
create policy "calls_delete_participant" on public.calls
  for delete to anon, authenticated using (public.uchat_uid() = any(participant_uids));

drop policy if exists "ice_select_participant" on public.call_ice_candidates;
create policy "ice_select_participant" on public.call_ice_candidates
  for select to anon, authenticated using (public.uchat_uid() = any(participant_uids));
drop policy if exists "ice_insert_sender" on public.call_ice_candidates;
create policy "ice_insert_sender" on public.call_ice_candidates
  for insert to anon, authenticated with check (public.uchat_uid() = sender_id and public.uchat_uid() = any(participant_uids));

drop policy if exists "reports_insert_own" on public.reports;
create policy "reports_insert_own" on public.reports
  for insert to anon, authenticated with check (public.uchat_uid() = reporter_id);
drop policy if exists "reports_admin_select" on public.reports;
create policy "reports_admin_select" on public.reports
  for select to anon, authenticated using (public.uchat_is_admin(public.uchat_uid()));
drop policy if exists "reports_admin_update" on public.reports;
create policy "reports_admin_update" on public.reports
  for update to anon, authenticated using (public.uchat_is_admin(public.uchat_uid()))
  with check (public.uchat_is_admin(public.uchat_uid()));
drop policy if exists "reports_admin_delete" on public.reports;
create policy "reports_admin_delete" on public.reports
  for delete to anon, authenticated using (public.uchat_is_admin(public.uchat_uid()));

do $rt$
declare
  tbl text;
begin
  foreach tbl in array array[
    'profiles', 'conversations', 'messages', 'calls', 'call_ice_candidates',
    'channels', 'channel_posts', 'contacts', 'chat_prefs', 'user_settings',
    'blocked_users', 'followed_channels'
  ] loop
    begin
      execute format('alter publication supabase_realtime add table public.%I', tbl);
    exception when duplicate_object or undefined_object then
      null;
    end;
  end loop;
end $rt$;

insert into storage.buckets (id, name, public)
values ('uchat-media', 'uchat-media', true)
on conflict (id) do nothing;

drop policy if exists "uchat_media_public_read" on storage.objects;
create policy "uchat_media_public_read" on storage.objects
  for select to public using (bucket_id = 'uchat-media');
drop policy if exists "uchat_media_auth_upload" on storage.objects;
create policy "uchat_media_auth_upload" on storage.objects
  for insert to anon, authenticated with check (bucket_id = 'uchat-media');
drop policy if exists "uchat_media_auth_update" on storage.objects;
create policy "uchat_media_auth_update" on storage.objects
  for update to anon, authenticated using (bucket_id = 'uchat-media');
drop policy if exists "uchat_media_auth_delete" on storage.objects;
create policy "uchat_media_auth_delete" on storage.objects
  for delete to anon, authenticated using (bucket_id = 'uchat-media');

grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on
  public.profiles, public.user_settings, public.contacts, public.blocked_users,
  public.conversations, public.chat_prefs, public.messages, public.channels,
  public.channel_posts, public.followed_channels, public.calls,
  public.call_ice_candidates, public.reports
to anon, authenticated;
grant execute on function public.uchat_uid() to anon, authenticated;
grant execute on function public.uchat_username_available(text) to anon, authenticated;
grant execute on function public.uchat_signup(text, text, text) to anon, authenticated;
grant execute on function public.uchat_signin(text, text) to anon, authenticated;
grant execute on function public.uchat_signout() to anon, authenticated;
grant execute on function public.uchat_validate_session() to anon, authenticated;

-- ============================================================================
-- UChat Web — WhatsApp-Style Linked Devices & QR Pairing Protocol
-- ============================================================================

alter table public.user_sessions
  add column if not exists id uuid not null default gen_random_uuid(),
  add column if not exists device_name text not null default 'Android Device',
  add column if not exists device_type text not null default 'mobile',
  add column if not exists platform text not null default 'Android',
  add column if not exists last_active_at timestamptz not null default now();

create unique index if not exists idx_user_sessions_id on public.user_sessions (id);

create table if not exists public.qr_link_requests (
  qr_code_hash text primary key,
  pairing_code_hash text not null,
  poll_secret_hash text not null,
  device_name text not null default 'Web Browser',
  platform text not null default 'Web',
  status text not null default 'pending',
  approved_user_id text,
  approved_session_id uuid,
  issued_token text,
  expires_at timestamptz not null,
  created_at timestamptz not null default now()
);
create index if not exists idx_qr_link_pairing_hash on public.qr_link_requests (pairing_code_hash);
create index if not exists idx_qr_link_expires on public.qr_link_requests (expires_at);

alter table public.qr_link_requests enable row level security;

create or replace function public.uchat_web_create_qr(
  p_device_name text default 'Web Browser',
  p_platform text default 'Web'
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_qr_code text := encode(gen_random_bytes(24), 'hex');
  v_poll_secret text := encode(gen_random_bytes(32), 'hex');
  v_alphabet text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  v_raw_bytes bytea := gen_random_bytes(8);
  v_pairing_clean text := '';
  v_pairing_display text;
  v_device text := left(coalesce(nullif(trim(regexp_replace(coalesce(p_device_name, ''), '[[:cntrl:]]', '', 'g')), ''), 'Web Browser'), 60);
  v_platform text := left(coalesce(nullif(trim(regexp_replace(coalesce(p_platform, ''), '[[:cntrl:]]', '', 'g')), ''), 'Web'), 40);
  v_expires timestamptz := now() + interval '120 seconds';
  i int;
begin
  delete from public.qr_link_requests where expires_at <= now() or status = 'claimed';

  for i in 0..7 loop
    v_pairing_clean := v_pairing_clean || substr(v_alphabet, (get_byte(v_raw_bytes, i) % length(v_alphabet)) + 1, 1);
  end loop;
  v_pairing_display := substr(v_pairing_clean, 1, 4) || '-' || substr(v_pairing_clean, 5, 4);

  insert into public.qr_link_requests (
    qr_code_hash,
    pairing_code_hash,
    poll_secret_hash,
    device_name,
    platform,
    status,
    expires_at,
    created_at
  ) values (
    encode(digest(convert_to(v_qr_code, 'UTF8'), 'sha256'), 'hex'),
    encode(digest(convert_to(v_pairing_clean, 'UTF8'), 'sha256'), 'hex'),
    encode(digest(convert_to(v_poll_secret, 'UTF8'), 'sha256'), 'hex'),
    v_device,
    v_platform,
    'pending',
    v_expires,
    now()
  );

  return jsonb_build_object(
    'qr_code', v_qr_code,
    'pairing_code', v_pairing_display,
    'poll_secret', v_poll_secret,
    'device_name', v_device,
    'platform', v_platform,
    'expires_at', v_expires
  );
end;
$fn$;

create or replace function public.uchat_approve_qr_link(
  p_code text,
  p_custom_device_name text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_raw text := trim(coalesce(p_code, ''));
  v_qr_hash text := encode(digest(convert_to(lower(v_raw), 'UTF8'), 'sha256'), 'hex');
  v_pair_clean text := upper(regexp_replace(v_raw, '[^A-Za-z0-9]', '', 'g'));
  v_pair_hash text := encode(digest(convert_to(v_pair_clean, 'UTF8'), 'sha256'), 'hex');
  v_req record;
  v_session_id uuid := gen_random_uuid();
  v_session_token text := encode(gen_random_bytes(32), 'hex');
  v_session_hash text;
  v_device_label text;
  v_now timestamptz := now();
begin
  if v_uid is null then
    raise exception 'Please sign in to UChat on your phone before linking a device.';
  end if;
  if v_raw = '' then
    raise exception 'Invalid QR code or pairing code.';
  end if;

  delete from public.qr_link_requests where expires_at <= v_now;

  select * into v_req
  from public.qr_link_requests
  where (qr_code_hash = v_qr_hash or pairing_code_hash = v_pair_hash)
    and status = 'pending'
    and expires_at > v_now
  limit 1
  for update;

  if v_req is null then
    raise exception 'QR code expired or already used. Refresh the QR code on UChat Web and scan again.';
  end if;

  v_device_label := coalesce(
    nullif(left(trim(regexp_replace(coalesce(p_custom_device_name, ''), '[[:cntrl:]]', '', 'g')), 60), ''),
    v_req.device_name
  );
  v_session_hash := encode(digest(convert_to(v_session_token, 'UTF8'), 'sha256'), 'hex');

  insert into public.user_sessions (
    id, token_hash, user_id, device_name, device_type, platform,
    last_active_at, expires_at, created_at
  ) values (
    v_session_id, v_session_hash, v_uid, v_device_label, 'web', v_req.platform,
    v_now, v_now + interval '30 days', v_now
  );

  update public.qr_link_requests
  set status = 'approved',
      approved_user_id = v_uid,
      approved_session_id = v_session_id,
      issued_token = v_session_token,
      device_name = v_device_label,
      expires_at = v_now + interval '60 seconds'
  where qr_code_hash = v_req.qr_code_hash;

  return jsonb_build_object(
    'id', v_session_id,
    'device_name', v_device_label,
    'device_type', 'web',
    'platform', v_req.platform,
    'last_active_at', v_now,
    'created_at', v_now,
    'expires_at', v_now + interval '30 days',
    'is_current', false
  );
end;
$fn$;

create or replace function public.uchat_web_claim_qr(
  p_qr_code text,
  p_poll_secret text
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_qr_hash text := encode(digest(convert_to(lower(trim(coalesce(p_qr_code, ''))), 'UTF8'), 'sha256'), 'hex');
  v_secret_hash text := encode(digest(convert_to(trim(coalesce(p_poll_secret, '')), 'UTF8'), 'sha256'), 'hex');
  v_req record;
  v_profile record;
  v_now timestamptz := now();
begin
  select * into v_req
  from public.qr_link_requests
  where qr_code_hash = v_qr_hash
    and poll_secret_hash = v_secret_hash
  limit 1
  for update;

  if v_req is null or v_req.expires_at <= v_now or v_req.status = 'claimed' then
    return jsonb_build_object('status', 'expired');
  end if;

  if v_req.status = 'pending' then
    return jsonb_build_object('status', 'pending');
  end if;

  if v_req.status = 'approved' and v_req.issued_token is not null and v_req.approved_user_id is not null then
    update public.qr_link_requests
    set status = 'claimed',
        issued_token = null
    where qr_code_hash = v_req.qr_code_hash;

    select id, username, display_name, avatar_url into v_profile
    from public.profiles
    where id = v_req.approved_user_id
    limit 1;

    return jsonb_build_object(
      'status', 'approved',
      'user_id', v_req.approved_user_id,
      'username', coalesce(v_profile.username, ''),
      'display_name', coalesce(v_profile.display_name, ''),
      'avatar_url', v_profile.avatar_url,
      'session_token', v_req.issued_token,
      'session_id', v_req.approved_session_id
    );
  end if;

  return jsonb_build_object('status', 'expired');
end;
$fn$;

create or replace function public.uchat_list_linked_devices()
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_token text := nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', '');
  v_current_hash text;
  v_result jsonb;
begin
  if v_uid is null or v_token is null then
    raise exception 'Please sign in first.';
  end if;
  v_current_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');

  delete from public.user_sessions where user_id = v_uid and expires_at <= now();
  update public.user_sessions set last_active_at = now() where token_hash = v_current_hash;

  select coalesce(
    jsonb_agg(
      jsonb_build_object(
        'id', s.id,
        'device_name', s.device_name,
        'device_type', s.device_type,
        'platform', s.platform,
        'last_active_at', s.last_active_at,
        'created_at', s.created_at,
        'expires_at', s.expires_at,
        'is_current', (s.token_hash = v_current_hash)
      )
      order by (s.token_hash = v_current_hash) desc, s.last_active_at desc
    ),
    '[]'::jsonb
  ) into v_result
  from public.user_sessions s
  where s.user_id = v_uid and s.expires_at > now();

  return v_result;
end;
$fn$;

create or replace function public.uchat_revoke_linked_device(p_session_id uuid)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_deleted int := 0;
begin
  if v_uid is null then
    raise exception 'Please sign in first.';
  end if;
  delete from public.user_sessions
  where id = p_session_id and user_id = v_uid;
  get diagnostics v_deleted = row_count;
  return v_deleted > 0;
end;
$fn$;

create or replace function public.uchat_revoke_all_web_devices()
returns int
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_deleted int := 0;
begin
  if v_uid is null then
    raise exception 'Please sign in first.';
  end if;
  delete from public.user_sessions
  where user_id = v_uid and device_type = 'web';
  get diagnostics v_deleted = row_count;
  return v_deleted;
end;
$fn$;

grant execute on function public.uchat_web_create_qr(text, text) to anon, authenticated;
grant execute on function public.uchat_approve_qr_link(text, text) to anon, authenticated;
grant execute on function public.uchat_web_claim_qr(text, text) to anon, authenticated;
grant execute on function public.uchat_list_linked_devices() to anon, authenticated;
grant execute on function public.uchat_revoke_linked_device(uuid) to anon, authenticated;
grant execute on function public.uchat_revoke_all_web_devices() to anon, authenticated;

-- ============================================================================
-- UChat Web — Ephemeral Phone-to-Web History Sync (WhatsApp Web Style)
-- Temporary session-bound chunks auto-delete immediately after web claims them
-- or expire after 10 minutes — zero permanent server storage.
-- ============================================================================

create table if not exists public.history_sync_batches (
  id uuid primary key default gen_random_uuid(),
  user_id text not null,
  target_session_id uuid not null references public.user_sessions(id) on delete cascade,
  batch_index int not null default 0,
  total_batches int not null default 1,
  payload jsonb not null,
  expires_at timestamptz not null default (now() + interval '10 minutes'),
  created_at timestamptz not null default now()
);
create index if not exists idx_history_sync_target on public.history_sync_batches (user_id, target_session_id, batch_index);
create index if not exists idx_history_sync_expires on public.history_sync_batches (expires_at);

alter table public.history_sync_batches enable row level security;

create or replace function public.uchat_push_history_sync_batch(
  p_target_session_id uuid,
  p_batch_index int,
  p_total_batches int,
  p_payload jsonb
)
returns uuid
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_batch_id uuid;
  v_existing_count int := 0;
begin
  if v_uid is null then
    raise exception 'Please sign in first.';
  end if;
  if p_payload is null then
    raise exception 'Sync payload cannot be empty.';
  end if;

  delete from public.history_sync_batches where expires_at <= now();

  if not exists (
    select 1 from public.user_sessions
    where id = p_target_session_id
      and user_id = v_uid
      and device_type = 'web'
      and expires_at > now()
  ) then
    raise exception 'Target web session is no longer active.';
  end if;

  select count(*) into v_existing_count
  from public.history_sync_batches
  where user_id = v_uid and target_session_id = p_target_session_id;

  if v_existing_count >= 30 then
    delete from public.history_sync_batches
    where id in (
      select id from public.history_sync_batches
      where user_id = v_uid and target_session_id = p_target_session_id
      order by created_at asc
      limit 1
    );
  end if;

  insert into public.history_sync_batches (
    user_id, target_session_id, batch_index, total_batches, payload, expires_at, created_at
  ) values (
    v_uid,
    p_target_session_id,
    greatest(0, coalesce(p_batch_index, 0)),
    greatest(1, coalesce(p_total_batches, 1)),
    p_payload,
    now() + interval '10 minutes',
    now()
  )
  returning id into v_batch_id;

  return v_batch_id;
end;
$fn$;

create or replace function public.uchat_pull_history_sync_batches()
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_token text := nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', '');
  v_session_id uuid;
  v_result jsonb;
begin
  if v_uid is null or v_token is null then
    raise exception 'Please sign in first.';
  end if;

  delete from public.history_sync_batches where expires_at <= now();

  select s.id into v_session_id
  from public.user_sessions s
  where s.token_hash = encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex')
    and s.user_id = v_uid
    and s.expires_at > now()
  limit 1;

  if v_session_id is null then
    return '[]'::jsonb;
  end if;

  select coalesce(
    jsonb_agg(
      jsonb_build_object(
        'id', b.id,
        'batch_index', b.batch_index,
        'total_batches', b.total_batches,
        'payload', b.payload,
        'created_at', b.created_at
      )
      order by b.batch_index asc, b.created_at asc
    ),
    '[]'::jsonb
  ) into v_result
  from public.history_sync_batches b
  where b.user_id = v_uid
    and b.target_session_id = v_session_id
    and b.expires_at > now();

  return v_result;
end;
$fn$;

create or replace function public.uchat_ack_history_sync_batches(p_batch_ids uuid[])
returns int
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_token text := nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', '');
  v_session_id uuid;
  v_deleted int := 0;
begin
  if v_uid is null or v_token is null or p_batch_ids is null then
    return 0;
  end if;

  select s.id into v_session_id
  from public.user_sessions s
  where s.token_hash = encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex')
    and s.user_id = v_uid
    and s.expires_at > now()
  limit 1;

  if v_session_id is null then
    return 0;
  end if;

  delete from public.history_sync_batches
  where user_id = v_uid
    and target_session_id = v_session_id
    and id = any(p_batch_ids);

  get diagnostics v_deleted = row_count;
  return v_deleted;
end;
$fn$;

grant execute on function public.uchat_push_history_sync_batch(uuid, int, int, jsonb) to anon, authenticated;
grant execute on function public.uchat_pull_history_sync_batches() to anon, authenticated;
grant execute on function public.uchat_ack_history_sync_batches(uuid[]) to anon, authenticated;

-- ============================================================================
-- ADMIN PANEL, VERIFIED SERVICE CHANNELS & USER MODERATION
-- ============================================================================

create extension if not exists pgcrypto;
set search_path = public, extensions;

alter table public.profiles add column if not exists is_admin boolean not null default false;
alter table public.profiles add column if not exists is_blocked boolean not null default false;

alter table public.channels add column if not exists is_verified boolean not null default false;
alter table public.channels add column if not exists is_official boolean not null default false;

alter table public.user_sessions add column if not exists admin_verified_until timestamptz;

create table if not exists public.admin_config (
  id text primary key,
  passcode_hash text not null,
  updated_at timestamptz not null default now()
);
alter table public.admin_config enable row level security;

-- Seed bcrypt-hashed 6-digit admin passcode on server only (no direct table access via RLS)
insert into public.admin_config (id, passcode_hash, updated_at)
values ('default', crypt('565400', gen_salt('bf', 10)), now())
on conflict (id) do update
  set passcode_hash = excluded.passcode_hash,
      updated_at = now();

-- Seed official @UChat admin account idempotently
do $seed_admin$
declare
  v_admin_uid text;
  v_now timestamptz := now();
begin
  select user_id into v_admin_uid
  from public.user_accounts
  where username_lower = 'uchat'
  limit 1;

  if v_admin_uid is null then
    select id into v_admin_uid
    from public.profiles
    where username_lower = 'uchat'
    limit 1;
  end if;

  if v_admin_uid is null then
    v_admin_uid := 'usr_uchat_admin';
  end if;

  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_admin_uid, 'uchat', crypt('@Pritam2009', gen_salt('bf', 10)), v_now)
  on conflict (username_lower) do update
    set password_hash = excluded.password_hash;

  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, online, last_seen, is_admin, is_blocked, discoverable, created_at, updated_at
  ) values (
    v_admin_uid, 'UChat', 'uchat', 'UChat', 'uchat',
    'Official UChat Administration', false, v_now, true, false, true, v_now, v_now
  )
  on conflict (id) do update
    set username = 'UChat',
        username_lower = 'uchat',
        display_name = coalesce(nullif(public.profiles.display_name, ''), 'UChat'),
        display_name_lower = lower(coalesce(nullif(public.profiles.display_name, ''), 'UChat')),
        is_admin = true,
        is_blocked = false,
        updated_at = v_now;

  insert into public.user_settings (user_id, created_at, updated_at)
  values (v_admin_uid, v_now, v_now)
  on conflict (user_id) do nothing;
end $seed_admin$;

-- Helper checks for admin and blocked status
create or replace function public.uchat_is_admin(p_uid text default public.uchat_uid())
returns boolean
language sql
stable
security definer
set search_path = public
as $fn$
  select exists (
    select 1
    from public.profiles p
    where p.id = p_uid
      and (p.is_admin = true or p.username_lower = 'uchat')
  );
$fn$;

create or replace function public.uchat_is_user_blocked(p_uid text default public.uchat_uid())
returns boolean
language sql
stable
security definer
set search_path = public
as $fn$
  select exists (
    select 1
    from public.profiles p
    where p.id = p_uid
      and p.is_blocked = true
  );
$fn$;

create or replace function public.uchat_require_verified_admin()
returns text
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_token text := nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', '');
  v_verified_until timestamptz;
begin
  if v_uid is null or v_token is null then
    raise exception 'Please sign in first.';
  end if;
  if not public.uchat_is_admin(v_uid) then
    raise exception 'Admin privileges are required.';
  end if;
  select s.admin_verified_until into v_verified_until
  from public.user_sessions s
  where s.token_hash = encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex')
    and s.user_id = v_uid
    and s.expires_at > now()
  limit 1;
  if v_verified_until is null or v_verified_until <= now() then
    raise exception 'Admin passcode verification required.';
  end if;
  return v_uid;
end;
$fn$;

-- Protect admin/blocked columns on profiles from non-admin self-modification
create or replace function public.uchat_protect_profile_admin_fields()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
begin
  if current_setting('uchat.bypass_admin_guard', true) = '1' then
    return new;
  end if;
  if new.is_admin is distinct from old.is_admin then
    new.is_admin := old.is_admin;
  end if;
  if new.is_blocked is distinct from old.is_blocked then
    new.is_blocked := old.is_blocked;
  end if;
  return new;
end;
$fn$;

drop trigger if exists trg_protect_profile_admin_fields on public.profiles;
create trigger trg_protect_profile_admin_fields
before update on public.profiles
for each row execute function public.uchat_protect_profile_admin_fields();

-- Protect official/verified flags on channels from forgery via standard REST inserts/updates
create or replace function public.uchat_protect_channel_verified_fields()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
begin
  if current_setting('uchat.bypass_admin_guard', true) = '1' then
    return new;
  end if;
  if tg_op = 'INSERT' then
    new.is_verified := false;
    new.is_official := false;
  elsif tg_op = 'UPDATE' then
    new.is_verified := old.is_verified;
    new.is_official := old.is_official;
  end if;
  return new;
end;
$fn$;

drop trigger if exists trg_protect_channel_verified_fields on public.channels;
create trigger trg_protect_channel_verified_fields
before insert or update on public.channels
for each row execute function public.uchat_protect_channel_verified_fields();

-- Enforce that blocked users CANNOT send messages to anyone
drop policy if exists "messages_insert_member" on public.messages;
create policy "messages_insert_member" on public.messages
  for insert to anon, authenticated
  with check (
    public.uchat_uid() = sender_id
    and public.uchat_uid() = any(member_uids)
    and not public.uchat_is_user_blocked(public.uchat_uid())
  );

-- Verify 6-digit admin passcode server-side
create or replace function public.uchat_admin_verify_passcode(p_passcode text)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_token text := nullif((nullif(current_setting('request.headers', true), '')::jsonb) ->> 'x-uchat-token', '');
  v_hash text;
  v_clean text := trim(coalesce(p_passcode, ''));
begin
  if v_uid is null or v_token is null then
    raise exception 'Please sign in first.';
  end if;
  if not public.uchat_is_admin(v_uid) then
    raise exception 'Only the official @UChat admin account can access the Admin Panel.';
  end if;
  if v_clean !~ '^[0-9]{6}$' then
    return false;
  end if;

  select passcode_hash into v_hash from public.admin_config where id = 'default' limit 1;
  if v_hash is null or v_hash <> crypt(v_clean, v_hash) then
    return false;
  end if;

  update public.user_sessions
  set admin_verified_until = now() + interval '12 hours'
  where token_hash = encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex')
    and user_id = v_uid
    and expires_at > now();

  return true;
end;
$fn$;

-- Dashboard analytics RPC
create or replace function public.uchat_admin_dashboard_stats()
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_total bigint := 0;
  v_active bigint := 0;
  v_last_24h bigint := 0;
  v_blocked bigint := 0;
  v_deactive bigint := 0;
  v_official_channels bigint := 0;
  v_open_reports bigint := 0;
  v_total_reports bigint := 0;
begin
  perform public.uchat_require_verified_admin();

  select count(*) into v_total from public.profiles;

  select count(*) into v_blocked
  from public.profiles
  where is_blocked = true;

  select count(*) into v_last_24h
  from public.profiles
  where created_at >= now() - interval '24 hours';

  select count(*) into v_active
  from public.profiles p
  where p.is_blocked = false
    and (
      p.online = true
      or p.last_seen >= now() - interval '7 days'
    );

  v_deactive := greatest(0, v_total - v_active);

  select count(*) into v_official_channels
  from public.channels
  where is_verified = true or is_official = true;

  select count(*) into v_total_reports from public.reports;
  select count(*) into v_open_reports from public.reports where coalesce(status, 'open') <> 'resolved';

  return jsonb_build_object(
    'total_users', v_total,
    'active_users', v_active,
    'created_last_24h', v_last_24h,
    'deactive_users', v_deactive,
    'blocked_users', v_blocked,
    'official_channels', v_official_channels,
    'open_reports', v_open_reports,
    'total_reports', v_total_reports
  );
end;
$fn$;

-- All Members list RPC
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
        'about', p.about,
        'avatar_url', p.avatar_url,
        'online', p.online,
        'last_seen', p.last_seen,
        'is_admin', (p.is_admin or p.username_lower = 'uchat'),
        'is_blocked', p.is_blocked,
        'created_at', p.created_at
      )
      order by p.created_at desc
    ),
    '[]'::jsonb
  ) into v_result
  from public.profiles p;

  return v_result;
end;
$fn$;

-- Block or unblock a user from sending messages
create or replace function public.uchat_admin_set_user_blocked(p_target_user_id text, p_blocked boolean)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_admin_uid text;
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  v_admin_uid := public.uchat_require_verified_admin();

  if v_target = '' then
    raise exception 'Target user ID is required.';
  end if;
  if v_target = v_admin_uid or public.uchat_is_admin(v_target) then
    raise exception 'Cannot block the official admin account.';
  end if;

  perform set_config('uchat.bypass_admin_guard', '1', true);
  update public.profiles
  set is_blocked = coalesce(p_blocked, false),
      updated_at = now()
  where id = v_target;

  if not found then
    raise exception 'User account not found.';
  end if;
  return true;
end;
$fn$;

-- Permanently delete a user account and revoke all active sessions
create or replace function public.uchat_admin_delete_user(p_target_user_id text)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_admin_uid text;
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  v_admin_uid := public.uchat_require_verified_admin();

  if v_target = '' then
    raise exception 'Target user ID is required.';
  end if;
  if v_target = v_admin_uid or public.uchat_is_admin(v_target) then
    raise exception 'Cannot delete the official admin account.';
  end if;

  delete from public.history_sync_batches where user_id = v_target;
  delete from public.qr_link_requests where approved_user_id = v_target;
  delete from public.user_sessions where user_id = v_target;
  delete from public.contacts where owner_id = v_target or contact_uid = v_target;
  delete from public.blocked_users where owner_id = v_target or blocked_uid = v_target;
  delete from public.chat_prefs where owner_id = v_target;
  delete from public.followed_channels where owner_id = v_target;
  delete from public.user_settings where user_id = v_target;
  delete from public.reports where reporter_id = v_target or target_uid = v_target;
  delete from public.profiles where id = v_target;
  delete from public.user_accounts where user_id = v_target;

  return true;
end;
$fn$;

-- Create an official verified service channel directly added to admin's Channels page
create or replace function public.uchat_admin_create_service_channel(
  p_name text,
  p_description text default '',
  p_avatar_url text default null
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_admin_uid text;
  v_admin_name text;
  v_clean_name text := trim(coalesce(p_name, ''));
  v_clean_desc text := left(trim(coalesce(p_description, '')), 300);
  v_clean_avatar text := nullif(trim(coalesce(p_avatar_url, '')), '');
  v_now timestamptz := now();
  v_row public.channels%rowtype;
begin
  v_admin_uid := public.uchat_require_verified_admin();

  if v_clean_name = '' then
    raise exception 'Service channel name is required.';
  end if;
  v_clean_name := left(v_clean_name, 80);

  select coalesce(nullif(display_name, ''), username, 'UChat') into v_admin_name
  from public.profiles
  where id = v_admin_uid
  limit 1;

  perform set_config('uchat.bypass_admin_guard', '1', true);
  insert into public.channels (
    name, description, owner_id, owner_name, avatar_url,
    follower_count, discoverable, is_verified, is_official,
    last_post_text, created_at, updated_at
  ) values (
    v_clean_name, v_clean_desc, v_admin_uid, coalesce(v_admin_name, 'UChat'), v_clean_avatar,
    1, true, true, true,
    '', v_now, v_now
  )
  returning * into v_row;

  insert into public.followed_channels (owner_id, channel_id, channel_name, created_at)
  values (v_admin_uid, v_row.id, v_clean_name, v_now)
  on conflict (owner_id, channel_id) do nothing;

  return jsonb_build_object(
    'id', v_row.id,
    'name', v_row.name,
    'description', v_row.description,
    'owner_id', v_row.owner_id,
    'owner_name', v_row.owner_name,
    'avatar_url', v_row.avatar_url,
    'follower_count', v_row.follower_count,
    'discoverable', v_row.discoverable,
    'is_verified', v_row.is_verified,
    'is_official', v_row.is_official,
    'last_post_text', v_row.last_post_text,
    'last_post_at', v_row.last_post_at,
    'created_at', v_row.created_at,
    'updated_at', v_row.updated_at
  );
end;
$fn$;

grant execute on function public.uchat_is_admin(text) to anon, authenticated;
grant execute on function public.uchat_is_user_blocked(text) to anon, authenticated;
grant execute on function public.uchat_admin_verify_passcode(text) to anon, authenticated;
grant execute on function public.uchat_admin_dashboard_stats() to anon, authenticated;
grant execute on function public.uchat_admin_list_members() to anon, authenticated;
grant execute on function public.uchat_admin_set_user_blocked(text, boolean) to anon, authenticated;
grant execute on function public.uchat_admin_delete_user(text) to anon, authenticated;
grant execute on function public.uchat_admin_create_service_channel(text, text, text) to anon, authenticated;

-- List all submitted user reports & app issues for Admin Panel
create or replace function public.uchat_admin_list_reports()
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
        'id', r.id,
        'reporter_id', r.reporter_id,
        'reporter_username', coalesce(rp.username, ''),
        'reporter_display_name', coalesce(nullif(rp.display_name, ''), rp.username, 'Unknown User'),
        'reporter_avatar_url', rp.avatar_url,
        'target_uid', r.target_uid,
        'target_username', tp.username,
        'category', r.category,
        'details', r.details,
        'status', coalesce(r.status, 'open'),
        'created_at', r.created_at
      )
      order by r.created_at desc
    ),
    '[]'::jsonb
  ) into v_result
  from public.reports r
  left join public.profiles rp on rp.id = r.reporter_id
  left join public.profiles tp on tp.id = r.target_uid;

  return v_result;
end;
$fn$;

-- Mark a report as open or resolved
create or replace function public.uchat_admin_update_report_status(p_report_id uuid, p_status text)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_status text := case when lower(trim(coalesce(p_status, ''))) = 'resolved' then 'resolved' else 'open' end;
begin
  perform public.uchat_require_verified_admin();

  update public.reports
  set status = v_status
  where id = p_report_id;

  if not found then
    raise exception 'Report not found.';
  end if;
  return true;
end;
$fn$;

-- Permanently delete a report from Admin Panel
create or replace function public.uchat_admin_delete_report(p_report_id uuid)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
begin
  perform public.uchat_require_verified_admin();

  delete from public.reports where id = p_report_id;
  return true;
end;
$fn$;

grant execute on function public.uchat_admin_list_reports() to anon, authenticated;
grant execute on function public.uchat_admin_update_report_status(uuid, text) to anon, authenticated;
grant execute on function public.uchat_admin_delete_report(uuid) to anon, authenticated;

-- Allow channel owners (admins) and UChat app admins to permanently delete channel posts
drop policy if exists "channel_posts_delete_owner_or_admin" on public.channel_posts;
create policy "channel_posts_delete_owner_or_admin" on public.channel_posts
  for delete to anon, authenticated
  using (
    public.uchat_uid() = author_id
    or public.uchat_is_admin(public.uchat_uid())
    or exists (
      select 1 from public.channels c
      where c.id = channel_posts.channel_id
        and c.owner_id = public.uchat_uid()
    )
  );

-- ============================================================================
-- E2EE KEYS, SEEN-TRIGGERED AUTO-DELETE (3H PHOTOS / 12H TEXT & VOICE),
-- 7-DAY INACTIVITY AUTO-DELETE, SUPABASE STORAGE STATS, BUG REPORT RPC,
-- AND ADMIN-ONLY CHANNELS CLEANUP
-- ============================================================================

-- 1. E2EE public key column on profiles
alter table public.profiles add column if not exists e2ee_public_key text;

-- 2. Track exact seen_at timestamp on messages once delivered AND seen by all recipients
alter table public.messages add column if not exists seen_at timestamptz;
create index if not exists idx_messages_seen_at on public.messages (seen_at) where seen_at is not null;

create or replace function public.uchat_stamp_message_seen_at()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
begin
  if new.seen_at is null
     and coalesce(array_length(new.member_uids, 1), 0) > 1
     and new.delivered_to @> new.member_uids
     and new.read_by @> new.member_uids then
    new.seen_at := now();
  end if;
  return new;
end;
$fn$;

drop trigger if exists trg_messages_set_seen_at on public.messages;
create trigger trg_messages_set_seen_at
before insert or update of delivered_to, read_by on public.messages
for each row execute function public.uchat_stamp_message_seen_at();

-- 3. Restrict channel creation strictly to @UChat admin + allow admin delete + delete existing non-admin channels
drop policy if exists "channels_insert_owner" on public.channels;
create policy "channels_insert_owner" on public.channels
  for insert to anon, authenticated
  with check (public.uchat_uid() = owner_id and public.uchat_is_admin(public.uchat_uid()));

drop policy if exists "channels_admin_delete" on public.channels;
create policy "channels_admin_delete" on public.channels
  for delete to anon, authenticated
  using (public.uchat_is_admin(public.uchat_uid()));

-- Immediately remove any unauthorized channel created by a non-admin user
delete from public.channels
where coalesce(is_official, false) = false
  and coalesce(is_verified, false) = false
  and not public.uchat_is_admin(owner_id);

-- 4. Reliable bug/issue report submission RPC (bypasses admin-only SELECT RLS cleanly)
create or replace function public.uchat_submit_report(
  p_category text default 'app_feedback',
  p_details text default '',
  p_target_uid text default null
)
returns uuid
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_clean_details text := left(trim(coalesce(p_details, '')), 1000);
  v_clean_cat text := left(coalesce(nullif(trim(coalesce(p_category, '')), ''), 'general'), 40);
  v_clean_target text := nullif(left(trim(coalesce(p_target_uid, '')), 128), '');
  v_id uuid;
begin
  if v_uid is null then
    raise exception 'Please sign in before submitting a report.';
  end if;
  if v_clean_details = '' then
    raise exception 'Please describe the issue.';
  end if;

  insert into public.reports (reporter_id, target_uid, category, details, status, created_at)
  values (v_uid, v_clean_target, v_clean_cat, v_clean_details, 'open', now())
  returning id into v_id;

  return v_id;
end;
$fn$;

-- 5. Admin RPC: Supabase Storage & Database usage analytics
create or replace function public.uchat_admin_storage_stats()
returns jsonb
language plpgsql
security definer
set search_path = public, storage, extensions
as $fn$
declare
  v_storage_bytes bigint := 0;
  v_storage_files bigint := 0;
  v_db_bytes bigint := 0;
begin
  perform public.uchat_require_verified_admin();

  select
    coalesce(sum(coalesce((o.metadata ->> 'size')::bigint, 0)), 0),
    count(*)
  into v_storage_bytes, v_storage_files
  from storage.objects o
  where o.bucket_id = 'uchat-media';

  select coalesce(pg_database_size(current_database()), 0) into v_db_bytes;

  return jsonb_build_object(
    'storage_used_bytes', v_storage_bytes,
    'storage_file_count', v_storage_files,
    'database_used_bytes', v_db_bytes
  );
end;
$fn$;

-- 6. Admin RPC: Delete a specific channel & purge all non-admin channels
create or replace function public.uchat_admin_delete_channel(p_channel_id uuid)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_deleted int := 0;
begin
  perform public.uchat_require_verified_admin();
  delete from public.channel_posts where channel_id = p_channel_id;
  delete from public.followed_channels where channel_id = p_channel_id;
  delete from public.channels where id = p_channel_id;
  get diagnostics v_deleted = row_count;
  return v_deleted > 0;
end;
$fn$;

create or replace function public.uchat_admin_purge_non_admin_channels()
returns int
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_deleted int := 0;
begin
  perform public.uchat_require_verified_admin();
  delete from public.channels
  where coalesce(is_official, false) = false
    and coalesce(is_verified, false) = false
    and not public.uchat_is_admin(owner_id);
  get diagnostics v_deleted = row_count;
  return v_deleted;
end;
$fn$;

-- 7. Self-delete & 7-day inactivity account deletion RPCs
create or replace function public.uchat_delete_own_account()
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
begin
  if v_uid is null then
    raise exception 'Please sign in first.';
  end if;
  if public.uchat_is_admin(v_uid) then
    raise exception 'The official admin account cannot be auto-deleted.';
  end if;

  delete from public.history_sync_batches where user_id = v_uid;
  delete from public.qr_link_requests where approved_user_id = v_uid;
  delete from public.user_sessions where user_id = v_uid;
  delete from public.contacts where owner_id = v_uid or contact_uid = v_uid;
  delete from public.blocked_users where owner_id = v_uid or blocked_uid = v_uid;
  delete from public.chat_prefs where owner_id = v_uid;
  delete from public.followed_channels where owner_id = v_uid;
  delete from public.user_settings where user_id = v_uid;
  delete from public.reports where reporter_id = v_uid or target_uid = v_uid;
  delete from public.profiles where id = v_uid;
  delete from public.user_accounts where user_id = v_uid;
  return true;
end;
$fn$;

create or replace function public.uchat_purge_inactive_accounts_internal(p_inactive_days int default 7)
returns int
language plpgsql
security definer
set search_path = public, storage, extensions
as $fn$
declare
  v_days int := greatest(1, coalesce(p_inactive_days, 7));
  v_cutoff timestamptz := now() - make_interval(days => v_days);
  v_uid text;
  v_count int := 0;
begin
  for v_uid in
    select p.id
    from public.profiles p
    where coalesce(p.is_admin, false) = false
      and lower(coalesce(p.username_lower, '')) <> 'uchat'
      and coalesce(p.online, false) = false
      and greatest(
        coalesce(p.last_seen, p.created_at),
        coalesce(p.updated_at, p.created_at),
        p.created_at
      ) <= v_cutoff
  loop
    delete from public.history_sync_batches where user_id = v_uid;
    delete from public.qr_link_requests where approved_user_id = v_uid;
    delete from public.user_sessions where user_id = v_uid;
    delete from public.contacts where owner_id = v_uid or contact_uid = v_uid;
    delete from public.blocked_users where owner_id = v_uid or blocked_uid = v_uid;
    delete from public.chat_prefs where owner_id = v_uid;
    delete from public.followed_channels where owner_id = v_uid;
    delete from public.user_settings where user_id = v_uid;
    delete from public.reports where reporter_id = v_uid or target_uid = v_uid;
    delete from public.profiles where id = v_uid;
    delete from public.user_accounts where user_id = v_uid;
    v_count := v_count + 1;
  end loop;
  return v_count;
end;
$fn$;

create or replace function public.uchat_admin_purge_inactive_accounts(p_inactive_days int default 7)
returns int
language plpgsql
security definer
set search_path = public, extensions
as $fn$
begin
  perform public.uchat_require_verified_admin();
  return public.uchat_purge_inactive_accounts_internal(p_inactive_days);
end;
$fn$;

-- 8. Server-side pruning helper for seen messages (3h photos / 12h text & voice AFTER delivered & seen)
create or replace function public.uchat_prune_seen_messages_cron()
returns int
language plpgsql
security definer
set search_path = public, storage, extensions
as $fn$
declare
  v_msg record;
  v_obj_path text;
  v_marker text := '/storage/v1/object/public/uchat-media/';
  v_deleted int := 0;
begin
  for v_msg in
    select m.id, m.media_url, m.message_type
    from public.messages m
    where m.seen_at is not null
      and coalesce(array_length(m.member_uids, 1), 0) > 1
      and m.delivered_to @> m.member_uids
      and m.read_by @> m.member_uids
      and (
        (lower(m.message_type) = 'image' and m.seen_at <= now() - interval '3 hours')
        or (lower(m.message_type) <> 'image' and m.seen_at <= now() - interval '12 hours')
      )
    limit 200
  loop
    -- Note: Supabase forbids direct SQL DELETE on storage.objects;
    -- attached media files are deleted via the Supabase Storage API from clients.
    delete from public.messages where id = v_msg.id;
    v_deleted := v_deleted + 1;
  end loop;
  return v_deleted;
end;
$fn$;

-- Schedule automatic pg_cron jobs if pg_cron extension is available on the Supabase project
do $cron$
begin
  if exists (select 1 from pg_extension where extname = 'pg_cron') then
    perform cron.schedule(
      'uchat_prune_seen_messages_3h_12h',
      '*/15 * * * *',
      $$select public.uchat_prune_seen_messages_cron();$$
    );
    perform cron.schedule(
      'uchat_purge_inactive_7d_accounts',
      '0 3 * * *',
      $$select public.uchat_purge_inactive_accounts_internal(7);$$
    );
  end if;
exception when others then
  null;
end $cron$;

grant execute on function public.uchat_submit_report(text, text, text) to anon, authenticated;
grant execute on function public.uchat_admin_storage_stats() to anon, authenticated;
grant execute on function public.uchat_admin_delete_channel(uuid) to anon, authenticated;
grant execute on function public.uchat_admin_purge_non_admin_channels() to anon, authenticated;
grant execute on function public.uchat_delete_own_account() to anon, authenticated;
grant execute on function public.uchat_admin_purge_inactive_accounts(int) to anon, authenticated;

-- ============================================================================
-- UCHAT AFFILIATE ACCOUNTS, "NO ONE CAN REPLY" PERK, AUTOMATED "SERVICE
-- NOTIFICATION" ACCOUNT (ONLY ACCOUNT WITHOUT USERNAME), ADMIN REPLY AS
-- AFFILIATE/ADMIN, AND USERNAME MARKETPLACE
-- ============================================================================

-- 1. Profile columns for Affiliate status, Service Notification account, No-One-Can-Reply, Birthday & Privacy flags
alter table public.profiles add column if not exists is_affiliate boolean not null default false;
alter table public.profiles add column if not exists is_service_account boolean not null default false;
alter table public.profiles add column if not exists no_one_can_reply boolean not null default false;
alter table public.profiles add column if not exists birthday text not null default '';
alter table public.profiles add column if not exists show_profile_photo boolean not null default true;
alter table public.profiles add column if not exists show_birthday boolean not null default true;

-- Allow the single automated Service Notification account to have an empty username ('')
-- while enforcing strict uniqueness on non-empty usernames for all other accounts.
do $svc_idx$
begin
  if exists (
    select 1 from pg_constraint
    where conrelid = 'public.profiles'::regclass
      and conname = 'profiles_username_lower_key'
  ) then
    alter table public.profiles drop constraint profiles_username_lower_key;
  end if;
end $svc_idx$;

create unique index if not exists idx_profiles_username_lower_unique
  on public.profiles (username_lower)
  where is_service_account = false and username_lower <> '';

-- Sync account username trigger: skip service account which has no user_accounts row
create or replace function public.sync_account_username()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
begin
  if coalesce(new.is_service_account, false) = false
     and new.username_lower <> ''
     and new.username_lower is distinct from old.username_lower then
    update public.user_accounts set username_lower = new.username_lower where user_id = new.id;
  end if;
  return new;
end;
$fn$;

-- Seed the automated official "Service Notification" account (ONLY account without a username)
do $seed_service_notification$
declare
  v_now timestamptz := now();
begin
  perform set_config('uchat.bypass_admin_guard', '1', true);
  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, avatar_url, online, last_seen,
    show_last_seen, show_online, show_about, read_receipts, discoverable,
    is_admin, is_affiliate, is_service_account, no_one_can_reply, is_blocked,
    created_at, updated_at
  ) values (
    'uchat_service_notification',
    '',
    '',
    'Service Notification',
    'service notification',
    'Official automated notifications and security alerts from UChat.',
    'uchat://service_logo',
    false,
    v_now,
    false, false, true, false, false,
    false, false, true, true, false,
    v_now, v_now
  )
  on conflict (id) do update
    set username = '',
        username_lower = '',
        display_name = 'Service Notification',
        display_name_lower = 'service notification',
        avatar_url = 'uchat://service_logo',
        is_service_account = true,
        no_one_can_reply = true,
        discoverable = false,
        is_blocked = false,
        updated_at = v_now;
end $seed_service_notification$;

-- 2. Reserved Usernames Marketplace table & Device Login tracking table
create table if not exists public.reserved_usernames (
  username_lower text primary key,
  category text not null default 'Reserved',
  note text not null default '',
  reserved_by text not null default 'usr_uchat_admin',
  created_at timestamptz not null default now()
);
alter table public.reserved_usernames enable row level security;

drop policy if exists "reserved_usernames_select_all" on public.reserved_usernames;
create policy "reserved_usernames_select_all" on public.reserved_usernames
  for select to anon, authenticated using (true);

drop policy if exists "reserved_usernames_admin_write" on public.reserved_usernames;
create policy "reserved_usernames_admin_write" on public.reserved_usernames
  for all to anon, authenticated
  using (public.uchat_is_admin(public.uchat_uid()))
  with check (public.uchat_is_admin(public.uchat_uid()));

create table if not exists public.user_device_logins (
  user_id text not null,
  device_id text not null,
  device_name text not null default 'Android Device',
  ip_address text not null default '',
  location text not null default '',
  first_seen_at timestamptz not null default now(),
  last_seen_at timestamptz not null default now(),
  primary key (user_id, device_id)
);
alter table public.user_device_logins enable row level security;

drop policy if exists "user_device_logins_own" on public.user_device_logins;
create policy "user_device_logins_own" on public.user_device_logins
  for select to anon, authenticated using (public.uchat_uid() = user_id);

grant select, insert, update, delete on public.reserved_usernames, public.user_device_logins to anon, authenticated;

-- 3. Protect privilege columns on profiles (is_admin, is_affiliate, is_service_account, is_blocked, no_one_can_reply)
create or replace function public.uchat_protect_profile_admin_fields()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
begin
  if current_setting('uchat.bypass_admin_guard', true) = '1' then
    return new;
  end if;
  if new.is_admin is distinct from old.is_admin then
    new.is_admin := old.is_admin;
  end if;
  if new.is_affiliate is distinct from old.is_affiliate then
    new.is_affiliate := old.is_affiliate;
  end if;
  if new.is_service_account is distinct from old.is_service_account then
    new.is_service_account := old.is_service_account;
  end if;
  if new.is_blocked is distinct from old.is_blocked then
    new.is_blocked := old.is_blocked;
  end if;
  -- Only Admin or Affiliate accounts may toggle no_one_can_reply
  if new.no_one_can_reply is distinct from old.no_one_can_reply then
    if not (coalesce(old.is_admin, false) or coalesce(old.is_affiliate, false) or lower(coalesce(old.username_lower, '')) = 'uchat') then
      new.no_one_can_reply := false;
    end if;
  end if;
  -- Prevent non-service accounts from setting empty username or claiming a reserved marketplace username
  if coalesce(old.is_service_account, false) = false and new.username_lower is distinct from old.username_lower then
    if new.username_lower = '' then
      raise exception 'Username cannot be empty.';
    end if;
    if exists (select 1 from public.reserved_usernames r where r.username_lower = lower(trim(new.username_lower))) then
      raise exception 'Username @% is not available.', new.username_lower;
    end if;
  end if;
  return new;
end;
$fn$;

-- 4. Server-side trigger on messages: enforce "You cannot reply" when peer is Service Notification
--    or an Admin/Affiliate account with no_one_can_reply = true
create or replace function public.uchat_enforce_message_no_reply_guard()
returns trigger
language plpgsql
security definer
set search_path = public
as $fn$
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
             or (
               (coalesce(v_peer.is_admin, false) or coalesce(v_peer.is_affiliate, false) or lower(coalesce(v_peer.username_lower, '')) = 'uchat')
               and coalesce(v_peer.no_one_can_reply, false)
             ) then
            raise exception 'You cannot reply';
          end if;
        elsif v_peer_uid = 'uchat_service_notification' then
          raise exception 'You cannot reply';
        end if;
      end if;
    end loop;
  end if;

  return new;
end;
$fn$;

drop trigger if exists trg_messages_enforce_no_reply on public.messages;
create trigger trg_messages_enforce_no_reply
before insert on public.messages
for each row execute function public.uchat_enforce_message_no_reply_guard();

-- 5. Internal helper to deliver a direct message from any sender (e.g., Service Notification, Admin, or Affiliate)
create or replace function public.uchat_deliver_system_or_privileged_dm(
  p_sender_id text,
  p_recipient_id text,
  p_text text
)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_sender record;
  v_recipient record;
  v_uid_a text;
  v_uid_b text;
  v_conv_id text;
  v_members text[];
  v_names jsonb;
  v_usernames jsonb;
  v_now timestamptz := now();
  v_preview text;
begin
  select id, username, display_name, avatar_url into v_sender
  from public.profiles where id = p_sender_id limit 1;
  if v_sender is null then
    raise exception 'Sender profile not found.';
  end if;

  select id, username, display_name, avatar_url into v_recipient
  from public.profiles where id = p_recipient_id limit 1;
  if v_recipient is null then
    raise exception 'Recipient profile not found.';
  end if;

  if p_sender_id <= p_recipient_id then
    v_uid_a := p_sender_id;
    v_uid_b := p_recipient_id;
  else
    v_uid_a := p_recipient_id;
    v_uid_b := p_sender_id;
  end if;

  v_conv_id := 'direct_' || v_uid_a || '_' || v_uid_b;
  v_members := array[v_uid_a, v_uid_b];
  v_names := jsonb_build_object(
    p_sender_id, coalesce(nullif(v_sender.display_name, ''), nullif(v_sender.username, ''), 'Service Notification'),
    p_recipient_id, coalesce(nullif(v_recipient.display_name, ''), v_recipient.username)
  );
  v_usernames := jsonb_build_object(
    p_sender_id, coalesce(v_sender.username, ''),
    p_recipient_id, coalesce(v_recipient.username, '')
  );
  v_preview := left(regexp_replace(coalesce(p_text, ''), '\[/?(b|i|u|s)\]|\[color=#[0-9A-Fa-f]{6}\]|\[/color\]', '', 'gi'), 140);

  insert into public.conversations (
    id, kind, member_uids, admin_uids, title, description,
    member_names, member_usernames,
    last_message_text, last_message_type, last_message_sender_id, last_message_at,
    created_by, created_at, updated_at
  ) values (
    v_conv_id, 'direct', v_members, array[p_sender_id], '', '',
    v_names, v_usernames,
    v_preview, 'text', p_sender_id, v_now,
    p_sender_id, v_now, v_now
  )
  on conflict (id) do update
    set member_names = public.conversations.member_names || excluded.member_names,
        member_usernames = public.conversations.member_usernames || excluded.member_usernames,
        last_message_text = excluded.last_message_text,
        last_message_type = 'text',
        last_message_sender_id = p_sender_id,
        last_message_at = v_now,
        updated_at = v_now;

  perform set_config('uchat.bypass_no_reply_guard', '1', true);
  insert into public.messages (
    conversation_id, sender_id, sender_name, member_uids,
    message_type, text, delivered_to, read_by, created_at, updated_at
  ) values (
    v_conv_id,
    p_sender_id,
    coalesce(nullif(v_sender.display_name, ''), nullif(v_sender.username, ''), 'Service Notification'),
    v_members,
    'text',
    left(trim(coalesce(p_text, '')), 4000),
    array[p_sender_id],
    array[p_sender_id],
    v_now,
    v_now
  );

  insert into public.chat_prefs (owner_id, conversation_id, unread_count, hidden, archived, created_at, updated_at)
  values (p_recipient_id, v_conv_id, 1, false, false, v_now, v_now)
  on conflict (owner_id, conversation_id) do update
    set unread_count = public.chat_prefs.unread_count + 1,
        hidden = false,
        updated_at = v_now;

  insert into public.chat_prefs (owner_id, conversation_id, unread_count, hidden, archived, created_at, updated_at)
  values (p_sender_id, v_conv_id, 0, false, false, v_now, v_now)
  on conflict (owner_id, conversation_id) do update
    set hidden = false,
        updated_at = v_now;

  return v_conv_id;
end;
$fn$;

-- 6. Update uchat_username_available & uchat_signup to check reserved_usernames
create or replace function public.uchat_username_available(p_username text)
returns boolean
language sql
stable
security definer
set search_path = public
as $fn$
  select
    lower(trim(coalesce(p_username, ''))) ~ '^[a-z0-9_]{3,24}$'
    and not exists (select 1 from public.user_accounts where username_lower = lower(trim(coalesce(p_username, ''))))
    and not exists (select 1 from public.profiles where username_lower = lower(trim(coalesce(p_username, ''))))
    and not exists (select 1 from public.reserved_usernames where username_lower = lower(trim(coalesce(p_username, ''))));
$fn$;

create or replace function public.uchat_signup(p_username text, p_display_name text, p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := trim(coalesce(p_display_name, ''));
  v_password text := coalesce(p_password, '');
  v_user_id text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;
  if length(v_display_name) < 1 or length(v_display_name) > 60 then
    raise exception 'Display name must be between 1 and 60 characters.';
  end if;
  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Password must be at least 6 characters.';
  end if;
  if exists (select 1 from public.reserved_usernames where username_lower = v_username) then
    raise exception 'Username @% is not available.', v_username;
  end if;
  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username) then
    raise exception 'Username @% is not available. Pick another or switch to Sign In.', v_username;
  end if;

  v_user_id := 'usr_' || encode(gen_random_bytes(12), 'hex');
  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_now);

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

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, expires_at, created_at)
  values (v_token_hash, v_user_id, v_now + interval '90 days', v_now);

  return jsonb_build_object(
    'user_id', v_user_id,
    'username', v_username,
    'display_name', v_display_name,
    'session_token', v_token
  );
end;
$fn$;

-- 7. Service Notification RPCs: Welcome message on signup & New Login Detected on another device
create or replace function public.uchat_service_send_welcome(
  p_username text default '',
  p_device_id text default '',
  p_device_name text default 'Android Device'
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_username text;
  v_clean_dev text := left(trim(coalesce(p_device_id, '')), 80);
  v_clean_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_conv_id text;
  v_welcome_text text;
begin
  if v_uid is null or v_uid = 'uchat_service_notification' then
    return false;
  end if;

  select username into v_username from public.profiles where id = v_uid limit 1;
  v_username := coalesce(nullif(trim(coalesce(v_username, '')), ''), trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));

  if v_clean_dev <> '' then
    insert into public.user_device_logins (user_id, device_id, device_name, first_seen_at, last_seen_at)
    values (v_uid, v_clean_dev, v_clean_dev_name, now(), now())
    on conflict (user_id, device_id) do update
      set device_name = excluded.device_name,
          last_seen_at = now();
  end if;

  if 'uchat_service_notification' <= v_uid then
    v_conv_id := 'direct_uchat_service_notification_' || v_uid;
  else
    v_conv_id := 'direct_' || v_uid || '_uchat_service_notification';
  end if;

  -- Idempotency guard: only send welcome message once per user
  if exists (
    select 1 from public.messages
    where conversation_id = v_conv_id
      and sender_id = 'uchat_service_notification'
      and text like '%Welcome to UChat!%'
  ) then
    return false;
  end if;

  v_welcome_text := E'🎉 Welcome to UChat!\nYour UChat account has been successfully created with this username @'
    || v_username
    || E' . You''re all set to connect and chat.\nMade with ❤️ in India 🇮🇳';

  perform public.uchat_deliver_system_or_privileged_dm(
    'uchat_service_notification',
    v_uid,
    v_welcome_text
  );

  return true;
end;
$fn$;

create or replace function public.uchat_service_record_device_login(
  p_device_id text,
  p_device_name text default 'Android Device',
  p_ip_address text default 'Unavailable',
  p_location text default 'Unavailable',
  p_login_date text default '',
  p_login_time text default ''
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 80);
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_ip text := left(coalesce(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(now(), 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(now(), 'HH12:MI AM'));
  v_has_other_device boolean := false;
  v_already_known boolean := false;
  v_active_other_sessions boolean := false;
  v_msg text;
begin
  if v_uid is null or v_dev_id = '' or v_uid = 'uchat_service_notification' then
    return false;
  end if;

  select exists (
    select 1 from public.user_device_logins
    where user_id = v_uid and device_id = v_dev_id
  ) into v_already_known;

  select exists (
    select 1 from public.user_device_logins
    where user_id = v_uid and device_id <> v_dev_id
  ) into v_has_other_device;

  select (count(*) > 1) into v_active_other_sessions
  from public.user_sessions
  where user_id = v_uid and expires_at > now();

  insert into public.user_device_logins (
    user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at
  ) values (
    v_uid, v_dev_id, v_dev_name, v_ip, v_loc, now(), now()
  )
  on conflict (user_id, device_id) do update
    set device_name = excluded.device_name,
        ip_address = excluded.ip_address,
        location = excluded.location,
        last_seen_at = now();

  if not v_already_known and (v_has_other_device or v_active_other_sessions) then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;

    perform public.uchat_deliver_system_or_privileged_dm(
      'uchat_service_notification',
      v_uid,
      v_msg
    );
    return true;
  end if;

  return false;
end;
$fn$;

-- 8. Affiliate & Admin Perk RPC: Toggle "No one can reply"
create or replace function public.uchat_set_no_one_can_reply(p_enabled boolean)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_allowed boolean := false;
begin
  if v_uid is null then
    raise exception 'Please sign in first.';
  end if;

  select (coalesce(is_admin, false) or coalesce(is_affiliate, false) or lower(coalesce(username_lower, '')) = 'uchat')
  into v_allowed
  from public.profiles
  where id = v_uid
  limit 1;

  if not coalesce(v_allowed, false) then
    raise exception 'Only UChat Affiliate and Admin accounts can enable "No one can reply".';
  end if;

  perform set_config('uchat.bypass_admin_guard', '1', true);
  update public.profiles
  set no_one_can_reply = coalesce(p_enabled, false),
      updated_at = now()
  where id = v_uid;

  return true;
end;
$fn$;

-- 9. Admin RPCs: Affiliate promotion, Reply as Affiliate/Admin, and Username Marketplace
create or replace function public.uchat_admin_set_affiliate(
  p_target_user_id text,
  p_affiliate boolean
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  perform public.uchat_require_verified_admin();

  if v_target = '' or v_target = 'uchat_service_notification' then
    raise exception 'Invalid target user account.';
  end if;

  perform set_config('uchat.bypass_admin_guard', '1', true);
  update public.profiles
  set is_affiliate = coalesce(p_affiliate, false),
      no_one_can_reply = case when coalesce(p_affiliate, false) = false and not is_admin then false else no_one_can_reply end,
      updated_at = now()
  where id = v_target;

  if not found then
    raise exception 'User account not found.';
  end if;

  return true;
end;
$fn$;

create or replace function public.uchat_admin_send_message_as(
  p_sender_id text,
  p_recipient_id text,
  p_text text
)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_admin_uid text;
  v_sender text := trim(coalesce(p_sender_id, ''));
  v_recipient text := trim(coalesce(p_recipient_id, ''));
  v_clean_text text := left(trim(coalesce(p_text, '')), 4000);
  v_is_valid_sender boolean := false;
begin
  v_admin_uid := public.uchat_require_verified_admin();

  if v_sender = '' or v_recipient = '' or v_clean_text = '' then
    raise exception 'Sender, recipient, and reply message are required.';
  end if;

  select (
    id = v_admin_uid
    or coalesce(is_admin, false)
    or coalesce(is_affiliate, false)
    or lower(coalesce(username_lower, '')) = 'uchat'
  )
  into v_is_valid_sender
  from public.profiles
  where id = v_sender
  limit 1;

  if not coalesce(v_is_valid_sender, false) then
    raise exception 'Replies can only be sent from the Admin account or a verified UChat Affiliate account.';
  end if;

  return public.uchat_deliver_system_or_privileged_dm(v_sender, v_recipient, v_clean_text);
end;
$fn$;

create or replace function public.uchat_admin_list_reserved_usernames()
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
        'username_lower', r.username_lower,
        'category', r.category,
        'note', r.note,
        'reserved_by', r.reserved_by,
        'created_at', r.created_at
      )
      order by r.created_at desc
    ),
    '[]'::jsonb
  ) into v_result
  from public.reserved_usernames r;

  return v_result;
end;
$fn$;

create or replace function public.uchat_admin_reserve_usernames(
  p_usernames text[],
  p_category text default 'Reserved',
  p_note text default ''
)
returns int
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_admin_uid text;
  v_raw text;
  v_clean text;
  v_cat text := left(coalesce(nullif(trim(coalesce(p_category, '')), ''), 'Reserved'), 32);
  v_note text := left(trim(coalesce(p_note, '')), 240);
  v_count int := 0;
begin
  v_admin_uid := public.uchat_require_verified_admin();

  if p_usernames is null then
    return 0;
  end if;

  foreach v_raw in array p_usernames loop
    v_clean := lower(trim(regexp_replace(coalesce(v_raw, ''), '^@+', '')));
    if v_clean ~ '^[a-z0-9_]{3,24}$' and v_clean <> 'uchat' then
      insert into public.reserved_usernames (username_lower, category, note, reserved_by, created_at)
      values (v_clean, v_cat, v_note, v_admin_uid, now())
      on conflict (username_lower) do update
        set category = excluded.category,
            note = case when excluded.note <> '' then excluded.note else public.reserved_usernames.note end;
      v_count := v_count + 1;
    end if;
  end loop;

  return v_count;
end;
$fn$;

create or replace function public.uchat_admin_release_reserved_username(p_username text)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_clean text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
begin
  perform public.uchat_require_verified_admin();
  delete from public.reserved_usernames where username_lower = v_clean;
  return true;
end;
$fn$;

create or replace function public.uchat_admin_takeover_username(
  p_target_user_id text,
  p_new_username text default '',
  p_category text default 'Legal',
  p_note text default '',
  p_reserve_old boolean default true,
  p_notify_user boolean default true
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_admin_uid text;
  v_target_id text := trim(coalesce(p_target_user_id, ''));
  v_target record;
  v_old_username text;
  v_new_username text := lower(trim(regexp_replace(coalesce(p_new_username, ''), '^@+', '')));
  v_cat text := left(coalesce(nullif(trim(coalesce(p_category, '')), ''), 'Legal'), 32);
  v_note text := left(trim(coalesce(p_note, '')), 240);
  v_attempt int := 0;
begin
  v_admin_uid := public.uchat_require_verified_admin();

  select id, username, username_lower, display_name, is_admin, is_service_account
  into v_target
  from public.profiles
  where id = v_target_id
  limit 1;

  if v_target is null then
    raise exception 'Target user account not found.';
  end if;
  if coalesce(v_target.is_admin, false) or lower(coalesce(v_target.username_lower, '')) = 'uchat' then
    raise exception 'Cannot take over the official @UChat admin username.';
  end if;
  if coalesce(v_target.is_service_account, false) or v_target.id = 'uchat_service_notification' then
    raise exception 'Service Notification does not have a username.';
  end if;

  v_old_username := v_target.username_lower;

  if v_new_username = '' then
    loop
      v_attempt := v_attempt + 1;
      v_new_username := left(regexp_replace(v_old_username, '[^a-z0-9]', '', 'g'), 14)
        || '_' || substr(encode(gen_random_bytes(3), 'hex'), 1, 5);
      exit when not exists (select 1 from public.profiles where username_lower = v_new_username)
            and not exists (select 1 from public.user_accounts where username_lower = v_new_username)
            and not exists (select 1 from public.reserved_usernames where username_lower = v_new_username)
            or v_attempt > 10;
    end loop;
  end if;

  if v_new_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Replacement username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;

  if exists (select 1 from public.profiles where username_lower = v_new_username and id <> v_target_id)
     or exists (select 1 from public.user_accounts where username_lower = v_new_username and user_id <> v_target_id) then
    raise exception 'Replacement username @% is already in use.', v_new_username;
  end if;

  perform set_config('uchat.bypass_admin_guard', '1', true);

  update public.profiles
  set username = v_new_username,
      username_lower = v_new_username,
      updated_at = now()
  where id = v_target_id;

  update public.user_accounts
  set username_lower = v_new_username
  where user_id = v_target_id;

  update public.contacts
  set username = v_new_username
  where contact_uid = v_target_id;

  update public.calls
  set caller_username = v_new_username
  where caller_id = v_target_id;

  update public.calls
  set callee_username = v_new_username
  where callee_id = v_target_id;

  update public.conversations
  set member_usernames = jsonb_set(coalesce(member_usernames, '{}'::jsonb), array[v_target_id], to_jsonb(v_new_username), true)
  where v_target_id = any(member_uids);

  if coalesce(p_reserve_old, true) and v_old_username <> '' then
    insert into public.reserved_usernames (username_lower, category, note, reserved_by, created_at)
    values (
      v_old_username,
      v_cat,
      case when v_note <> '' then v_note else 'Claimed from @' || v_old_username || ' by UChat Admin' end,
      v_admin_uid,
      now()
    )
    on conflict (username_lower) do update
      set category = excluded.category,
          note = excluded.note;
  end if;

  if coalesce(p_notify_user, true) then
    perform public.uchat_deliver_system_or_privileged_dm(
      'uchat_service_notification',
      v_target_id,
      E'🔔 Official Username Notice – UChat\n\nYour previous username @' || v_old_username
      || ' has been reserved by UChat Administration (' || v_cat
      || E').\nYour account username has been updated to @' || v_new_username || '.'
    );
  end if;

  return jsonb_build_object(
    'old_username', v_old_username,
    'new_username', v_new_username,
    'reserved', coalesce(p_reserve_old, true)
  );
end;
$fn$;

-- 10. Upgrade Admin Dashboard Stats, Members List, Reports List, and Inactivity Purge RPCs
create or replace function public.uchat_admin_dashboard_stats()
returns jsonb
language plpgsql
security definer
set search_path = public, storage, extensions
as $fn$
declare
  v_total bigint := 0;
  v_active bigint := 0;
  v_last_24h bigint := 0;
  v_blocked bigint := 0;
  v_deactive bigint := 0;
  v_affiliates bigint := 0;
  v_reserved bigint := 0;
  v_official_channels bigint := 0;
  v_open_reports bigint := 0;
  v_total_reports bigint := 0;
  v_storage_bytes bigint := 0;
  v_storage_files bigint := 0;
  v_db_bytes bigint := 0;
  v_inactive_7d bigint := 0;
begin
  perform public.uchat_require_verified_admin();

  select count(*) into v_total
  from public.profiles
  where coalesce(is_service_account, false) = false;

  select count(*) into v_blocked
  from public.profiles
  where is_blocked = true and coalesce(is_service_account, false) = false;

  select count(*) into v_affiliates
  from public.profiles
  where is_affiliate = true and coalesce(is_service_account, false) = false;

  select count(*) into v_reserved from public.reserved_usernames;

  select count(*) into v_last_24h
  from public.profiles
  where coalesce(is_service_account, false) = false
    and created_at >= now() - interval '24 hours';

  select count(*) into v_active
  from public.profiles p
  where coalesce(p.is_service_account, false) = false
    and p.is_blocked = false
    and (
      p.online = true
      or p.last_seen >= now() - interval '7 days'
    );

  v_deactive := greatest(0, v_total - v_active);

  select count(*) into v_inactive_7d
  from public.profiles p
  where coalesce(p.is_admin, false) = false
    and coalesce(p.is_service_account, false) = false
    and lower(coalesce(p.username_lower, '')) <> 'uchat'
    and coalesce(p.online, false) = false
    and greatest(
      coalesce(p.last_seen, p.created_at),
      coalesce(p.updated_at, p.created_at),
      p.created_at
    ) <= now() - interval '7 days';

  select count(*) into v_official_channels
  from public.channels
  where is_verified = true or is_official = true;

  select count(*) into v_total_reports from public.reports;
  select count(*) into v_open_reports from public.reports where coalesce(status, 'open') <> 'resolved';

  select
    coalesce(sum(coalesce((o.metadata ->> 'size')::bigint, 0)), 0),
    count(*)
  into v_storage_bytes, v_storage_files
  from storage.objects o
  where o.bucket_id = 'uchat-media';

  select coalesce(pg_database_size(current_database()), 0) into v_db_bytes;

  return jsonb_build_object(
    'total_users', v_total,
    'active_users', v_active,
    'created_last_24h', v_last_24h,
    'deactive_users', v_deactive,
    'blocked_users', v_blocked,
    'affiliate_users', v_affiliates,
    'reserved_usernames', v_reserved,
    'official_channels', v_official_channels,
    'open_reports', v_open_reports,
    'total_reports', v_total_reports,
    'storage_used_bytes', v_storage_bytes,
    'storage_file_count', v_storage_files,
    'database_used_bytes', v_db_bytes,
    'inactive_over_7_days', v_inactive_7d
  );
end;
$fn$;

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
  from public.profiles p;

  return v_result;
end;
$fn$;

create or replace function public.uchat_admin_list_reports()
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
        'id', r.id,
        'reporter_id', r.reporter_id,
        'reporter_username', coalesce(rp.username, ''),
        'reporter_display_name', coalesce(nullif(rp.display_name, ''), rp.username, 'Unknown User'),
        'reporter_avatar_url', rp.avatar_url,
        'reporter_about', coalesce(rp.about, ''),
        'reporter_is_affiliate', coalesce(rp.is_affiliate, false),
        'reporter_is_blocked', coalesce(rp.is_blocked, false),
        'reporter_online', coalesce(rp.online, false),
        'reporter_last_seen', rp.last_seen,
        'reporter_created_at', rp.created_at,
        'target_uid', r.target_uid,
        'target_username', tp.username,
        'category', r.category,
        'details', r.details,
        'status', coalesce(r.status, 'open'),
        'created_at', r.created_at
      )
      order by r.created_at desc
    ),
    '[]'::jsonb
  ) into v_result
  from public.reports r
  left join public.profiles rp on rp.id = r.reporter_id
  left join public.profiles tp on tp.id = r.target_uid;

  return v_result;
end;
$fn$;

create or replace function public.uchat_purge_inactive_accounts_internal(p_inactive_days int default 7)
returns int
language plpgsql
security definer
set search_path = public, storage, extensions
as $fn$
declare
  v_days int := greatest(1, coalesce(p_inactive_days, 7));
  v_cutoff timestamptz := now() - make_interval(days => v_days);
  v_uid text;
  v_count int := 0;
begin
  for v_uid in
    select p.id
    from public.profiles p
    where coalesce(p.is_admin, false) = false
      and coalesce(p.is_service_account, false) = false
      and p.id <> 'uchat_service_notification'
      and lower(coalesce(p.username_lower, '')) <> 'uchat'
      and coalesce(p.online, false) = false
      and greatest(
        coalesce(p.last_seen, p.created_at),
        coalesce(p.updated_at, p.created_at),
        p.created_at
      ) <= v_cutoff
  loop
    delete from public.user_device_logins where user_id = v_uid;
    delete from public.history_sync_batches where user_id = v_uid;
    delete from public.qr_link_requests where approved_user_id = v_uid;
    delete from public.user_sessions where user_id = v_uid;
    delete from public.contacts where owner_id = v_uid or contact_uid = v_uid;
    delete from public.blocked_users where owner_id = v_uid or blocked_uid = v_uid;
    delete from public.chat_prefs where owner_id = v_uid;
    delete from public.followed_channels where owner_id = v_uid;
    delete from public.user_settings where user_id = v_uid;
    delete from public.reports where reporter_id = v_uid or target_uid = v_uid;
    delete from public.profiles where id = v_uid;
    delete from public.user_accounts where user_id = v_uid;
    v_count := v_count + 1;
  end loop;
  return v_count;
end;
$fn$;

grant execute on function public.uchat_service_send_welcome(text, text, text) to anon, authenticated;
grant execute on function public.uchat_service_record_device_login(text, text, text, text, text, text) to anon, authenticated;
grant execute on function public.uchat_set_no_one_can_reply(boolean) to anon, authenticated;
grant execute on function public.uchat_admin_set_affiliate(text, boolean) to anon, authenticated;
grant execute on function public.uchat_admin_send_message_as(text, text, text) to anon, authenticated;
grant execute on function public.uchat_admin_list_reserved_usernames() to anon, authenticated;
grant execute on function public.uchat_admin_reserve_usernames(text[], text, text) to anon, authenticated;
grant execute on function public.uchat_admin_release_reserved_username(text) to anon, authenticated;
grant execute on function public.uchat_admin_takeover_username(text, text, text, text, boolean, boolean) to anon, authenticated;

-- ============================================================================
-- UChat v4 Automated Notifications, Affiliate Call Guard, Reaction Guard & Admin Purge
-- ============================================================================

-- 1. Auto-ensure uchat_service_notification profile always exists during system DM delivery
create or replace function public.uchat_deliver_system_or_privileged_dm(
  p_sender_id text,
  p_recipient_id text,
  p_text text
)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_sender record;
  v_recipient record;
  v_uid_a text;
  v_uid_b text;
  v_conv_id text;
  v_members text[];
  v_names jsonb;
  v_usernames jsonb;
  v_now timestamptz := now();
  v_preview text;
begin
  if p_sender_id = 'uchat_service_notification' then
    perform set_config('uchat.bypass_admin_guard', '1', true);
    insert into public.profiles (
      id, username, username_lower, display_name, display_name_lower,
      about, avatar_url, online, discoverable, show_last_seen, show_online,
      show_about, show_profile_photo, show_birthday, read_receipts,
      is_admin, is_affiliate, is_service_account, no_one_can_reply, is_blocked,
      created_at, updated_at
    ) values (
      'uchat_service_notification', '', '', 'Service Notification', 'service notification',
      'Official UChat notification', '__uchat_service_logo__', false, false, false, false,
      false, true, false, false,
      false, false, true, true, false,
      v_now, v_now
    )
    on conflict (id) do update
      set display_name = 'Service Notification',
          display_name_lower = 'service notification',
          username = '',
          username_lower = '',
          about = 'Official UChat notification',
          avatar_url = '__uchat_service_logo__',
          online = false,
          discoverable = false,
          show_last_seen = false,
          show_online = false,
          show_about = false,
          is_service_account = true,
          no_one_can_reply = true,
          updated_at = v_now;
  end if;

  select id, username, display_name, avatar_url into v_sender
  from public.profiles where id = p_sender_id limit 1;
  if v_sender is null then
    raise exception 'Sender profile not found.';
  end if;

  select id, username, display_name, avatar_url into v_recipient
  from public.profiles where id = p_recipient_id limit 1;
  if v_recipient is null then
    raise exception 'Recipient profile not found.';
  end if;

  if p_sender_id <= p_recipient_id then
    v_uid_a := p_sender_id;
    v_uid_b := p_recipient_id;
  else
    v_uid_a := p_recipient_id;
    v_uid_b := p_sender_id;
  end if;

  v_conv_id := 'direct_' || v_uid_a || '_' || v_uid_b;
  v_members := array[v_uid_a, v_uid_b];
  v_names := jsonb_build_object(
    p_sender_id, coalesce(nullif(v_sender.display_name, ''), nullif(v_sender.username, ''), 'Service Notification'),
    p_recipient_id, coalesce(nullif(v_recipient.display_name, ''), v_recipient.username)
  );
  v_usernames := jsonb_build_object(
    p_sender_id, coalesce(v_sender.username, ''),
    p_recipient_id, coalesce(v_recipient.username, '')
  );
  v_preview := left(regexp_replace(coalesce(p_text, ''), '\[/?(b|i|u|s)\]|\[color=#[0-9A-Fa-f]{6}\]|\[/color\]', '', 'gi'), 140);

  insert into public.conversations (
    id, kind, member_uids, admin_uids, title, description,
    member_names, member_usernames,
    last_message_text, last_message_type, last_message_sender_id, last_message_at,
    created_by, created_at, updated_at
  ) values (
    v_conv_id, 'direct', v_members, array[p_sender_id], '', '',
    v_names, v_usernames,
    v_preview, 'text', p_sender_id, v_now,
    p_sender_id, v_now, v_now
  )
  on conflict (id) do update
    set member_names = public.conversations.member_names || excluded.member_names,
        member_usernames = public.conversations.member_usernames || excluded.member_usernames,
        last_message_text = excluded.last_message_text,
        last_message_type = 'text',
        last_message_sender_id = p_sender_id,
        last_message_at = v_now,
        updated_at = v_now;

  perform set_config('uchat.bypass_no_reply_guard', '1', true);
  insert into public.messages (
    conversation_id, sender_id, sender_name, member_uids,
    message_type, text, delivered_to, read_by, created_at, updated_at
  ) values (
    v_conv_id,
    p_sender_id,
    coalesce(nullif(v_sender.display_name, ''), nullif(v_sender.username, ''), 'Service Notification'),
    v_members,
    'text',
    left(trim(coalesce(p_text, '')), 4000),
    array[p_sender_id],
    array[p_sender_id],
    v_now,
    v_now
  );

  insert into public.chat_prefs (owner_id, conversation_id, unread_count, hidden, archived, created_at, updated_at)
  values (p_recipient_id, v_conv_id, 1, false, false, v_now, v_now)
  on conflict (owner_id, conversation_id) do update
    set unread_count = public.chat_prefs.unread_count + 1,
        hidden = false,
        updated_at = v_now;

  insert into public.chat_prefs (owner_id, conversation_id, unread_count, hidden, archived, created_at, updated_at)
  values (p_sender_id, v_conv_id, 0, false, false, v_now, v_now)
  on conflict (owner_id, conversation_id) do update
    set hidden = false,
        updated_at = v_now;

  return v_conv_id;
end;
$$;

-- 2. Deliver automated Welcome message atomically inside uchat_signup
create or replace function public.uchat_signup(p_username text, p_display_name text, p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := trim(coalesce(p_display_name, ''));
  v_password text := coalesce(p_password, '');
  v_user_id text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_welcome_text text;
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;
  if length(v_display_name) < 1 or length(v_display_name) > 60 then
    raise exception 'Display name must be between 1 and 60 characters.';
  end if;
  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Password must be at least 6 characters.';
  end if;
  if exists (select 1 from public.reserved_usernames where username_lower = v_username) then
    raise exception 'Username @% is not available.', v_username;
  end if;
  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username) then
    raise exception 'Username @% is not available. Pick another or switch to Sign In.', v_username;
  end if;

  v_user_id := 'usr_' || encode(gen_random_bytes(12), 'hex');
  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_now);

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

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, expires_at, created_at)
  values (v_token_hash, v_user_id, v_now + interval '90 days', v_now);

  -- Atomically deliver Welcome message from Service Notification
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
    'session_token', v_token
  );
end;
$$;

-- 3. Reliable Login Alert RPC: sends immediately on every explicit sign-in or unrecognized device
drop function if exists public.uchat_service_record_device_login(text, text, text, text, text, text);
create or replace function public.uchat_service_record_device_login(
  p_device_id text,
  p_device_name text default 'Android Device',
  p_ip_address text default 'Unavailable',
  p_location text default 'Unavailable',
  p_login_date text default '',
  p_login_time text default '',
  p_is_explicit_login boolean default false
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 80);
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_ip text := left(coalesce(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_has_other_device boolean := false;
  v_already_known boolean := false;
  v_active_other_sessions boolean := false;
  v_msg text;
begin
  if v_uid is null or v_dev_id = '' or v_uid = 'uchat_service_notification' then
    return false;
  end if;

  select exists (
    select 1 from public.user_device_logins
    where user_id = v_uid and device_id = v_dev_id
  ) into v_already_known;

  select exists (
    select 1 from public.user_device_logins
    where user_id = v_uid and device_id <> v_dev_id
  ) into v_has_other_device;

  select (count(*) > 1) into v_active_other_sessions
  from public.user_sessions
  where user_id = v_uid and expires_at > now();

  insert into public.user_device_logins (
    user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at
  ) values (
    v_uid, v_dev_id, v_dev_name, v_ip, v_loc, now(), now()
  )
  on conflict (user_id, device_id) do update
    set device_name = excluded.device_name,
        ip_address = excluded.ip_address,
        location = excluded.location,
        last_seen_at = now();

  if coalesce(p_is_explicit_login, false) or (not v_already_known and (v_has_other_device or v_active_other_sessions)) then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;

    perform public.uchat_deliver_system_or_privileged_dm(
      'uchat_service_notification',
      v_uid,
      v_msg
    );
    return true;
  end if;

  return false;
end;
$$;

-- 4. UChat Web QR Login Alert: immediately sends Service Notification on QR link approval
drop function if exists public.uchat_approve_qr_link(text, text);
create or replace function public.uchat_approve_qr_link(
  p_code text,
  p_custom_device_name text default null,
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_raw text := trim(coalesce(p_code, ''));
  v_qr_hash text := encode(digest(convert_to(lower(v_raw), 'UTF8'), 'sha256'), 'hex');
  v_pair_clean text := upper(regexp_replace(v_raw, '[^A-Za-z0-9]', '', 'g'));
  v_pair_hash text := encode(digest(convert_to(v_pair_clean, 'UTF8'), 'sha256'), 'hex');
  v_req record;
  v_session_id uuid := gen_random_uuid();
  v_session_token text := encode(gen_random_bytes(32), 'hex');
  v_session_hash text;
  v_device_label text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_ip text := left(coalesce(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_msg text;
begin
  if v_uid is null then
    raise exception 'Please sign in to UChat on your phone before linking a device.';
  end if;
  if v_raw = '' then
    raise exception 'Invalid QR code or pairing code.';
  end if;

  delete from public.qr_link_requests where expires_at <= v_now;

  select * into v_req
  from public.qr_link_requests
  where (qr_code_hash = v_qr_hash or pairing_code_hash = v_pair_hash)
    and status = 'pending'
    and expires_at > v_now
  limit 1
  for update;

  if v_req is null then
    raise exception 'QR code expired or already used. Refresh the QR code on UChat Web and scan again.';
  end if;

  v_device_label := coalesce(
    nullif(left(trim(regexp_replace(coalesce(p_custom_device_name, ''), '[[:cntrl:]]', '', 'g')), 60), ''),
    v_req.device_name
  );
  v_session_hash := encode(digest(convert_to(v_session_token, 'UTF8'), 'sha256'), 'hex');

  insert into public.user_sessions (
    id, token_hash, user_id, device_name, device_type, platform,
    last_active_at, expires_at, created_at
  ) values (
    v_session_id, v_session_hash, v_uid, v_device_label, 'web', v_req.platform,
    v_now, v_now + interval '30 days', v_now
  );

  update public.qr_link_requests
  set status = 'approved',
      approved_user_id = v_uid,
      approved_session_id = v_session_id,
      issued_token = v_session_token,
      device_name = v_device_label,
      expires_at = v_now + interval '60 seconds'
  where qr_code_hash = v_req.qr_code_hash;

  v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected on UChat Web.\n\n'
    || '📅 Date: ' || v_date || E'\n'
    || '🕒 Time: ' || v_time || E'\n'
    || '🌐 IP Address: ' || v_ip || E'\n'
    || '💻 Device: ' || v_device_label || E' (UChat Web)\n'
    || '📍 Location: ' || v_loc;

  perform public.uchat_deliver_system_or_privileged_dm(
    'uchat_service_notification',
    v_uid,
    v_msg
  );

  return jsonb_build_object(
    'id', v_session_id,
    'device_name', v_device_label,
    'device_type', 'web',
    'platform', v_req.platform,
    'last_active_at', v_now,
    'created_at', v_now,
    'expires_at', v_now + interval '30 days',
    'is_current', false
  );
end;
$$;

-- 5. Server-side trigger: block emoji reactions in Service Notification & no-reply Admin/Affiliate chats
create or replace function public.uchat_enforce_reaction_no_reply_guard()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid text := public.uchat_uid();
  v_conv record;
  v_peer_uid text;
  v_peer record;
begin
  if current_setting('uchat.bypass_no_reply_guard', true) = '1' then
    return new;
  end if;
  if new.reactions is not distinct from old.reactions then
    return new;
  end if;

  select kind, member_uids into v_conv
  from public.conversations
  where id = new.conversation_id
  limit 1;

  if v_conv is null or v_conv.kind <> 'direct' then
    return new;
  end if;

  if 'uchat_service_notification' = any(v_conv.member_uids) then
    raise exception 'You cannot react with emojis in this chat';
  end if;

  select m into v_peer_uid
  from unnest(v_conv.member_uids) as m
  where m <> coalesce(v_uid, '')
  limit 1;

  if v_peer_uid is null then
    return new;
  end if;

  select is_admin, is_affiliate, is_service_account, no_one_can_reply, username_lower
  into v_peer
  from public.profiles
  where id = v_peer_uid
  limit 1;

  if v_peer is not null and (
    coalesce(v_peer.is_service_account, false)
    or (
      coalesce(v_peer.no_one_can_reply, false)
      and (coalesce(v_peer.is_admin, false) or coalesce(v_peer.is_affiliate, false) or lower(coalesce(v_peer.username_lower, '')) = 'uchat')
    )
  ) then
    raise exception 'You cannot react with emojis in this chat';
  end if;

  return new;
end;
$$;

drop trigger if exists trg_messages_block_reactions_no_reply on public.messages;
create trigger trg_messages_block_reactions_no_reply
before update of reactions on public.messages
for each row execute function public.uchat_enforce_reaction_no_reply_guard();

-- 6. Server-side trigger: block voice/video calls with Affiliate or Service Notification accounts
create or replace function public.uchat_enforce_call_restrictions()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_blocked boolean := false;
begin
  select exists (
    select 1 from public.profiles
    where id in (new.caller_id, new.callee_id)
      and (coalesce(is_affiliate, false) = true or coalesce(is_service_account, false) = true or id = 'uchat_service_notification')
  ) into v_blocked;

  if coalesce(v_blocked, false) then
    raise exception 'Voice and video calls are unavailable for this account';
  end if;
  return new;
end;
$$;

drop trigger if exists trg_calls_block_affiliate_or_service on public.calls;
create trigger trg_calls_block_affiliate_or_service
before insert on public.calls
for each row execute function public.uchat_enforce_call_restrictions();

-- 7. Admin RPC: delete all accounts except @UChat admin & Service Notification
create or replace function public.uchat_admin_delete_all_non_admin_users()
returns int
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text;
  v_count int := 0;
begin
  perform public.uchat_require_verified_admin();
  perform set_config('uchat.bypass_admin_guard', '1', true);

  for v_uid in
    select p.id
    from public.profiles p
    where coalesce(p.is_admin, false) = false
      and coalesce(p.is_service_account, false) = false
      and p.id <> 'uchat_service_notification'
      and lower(coalesce(p.username_lower, '')) <> 'uchat'
  loop
    delete from public.user_device_logins where user_id = v_uid;
    delete from public.history_sync_batches where user_id = v_uid;
    delete from public.qr_link_requests where approved_user_id = v_uid;
    delete from public.user_sessions where user_id = v_uid;
    delete from public.contacts where owner_id = v_uid or contact_uid = v_uid;
    delete from public.blocked_users where owner_id = v_uid or blocked_uid = v_uid;
    delete from public.chat_prefs where owner_id = v_uid;
    delete from public.followed_channels where owner_id = v_uid;
    delete from public.channels where owner_id = v_uid;
    delete from public.user_settings where user_id = v_uid;
    delete from public.reports where reporter_id = v_uid or target_uid = v_uid;
    delete from public.calls where caller_id = v_uid or callee_id = v_uid;
    delete from public.messages where sender_id = v_uid or v_uid = any(member_uids);
    delete from public.conversations where v_uid = any(member_uids);
    delete from public.profiles where id = v_uid;
    delete from public.user_accounts where user_id = v_uid;
    v_count := v_count + 1;
  end loop;

  delete from public.user_accounts ua
  where lower(coalesce(ua.username_lower, '')) <> 'uchat'
    and not exists (
      select 1 from public.profiles p
      where p.id = ua.user_id and coalesce(p.is_admin, false) = true
    );

  return v_count;
end;
$$;

grant execute on function public.uchat_service_record_device_login(text, text, text, text, text, text, boolean) to anon, authenticated;
grant execute on function public.uchat_approve_qr_link(text, text, text, text, text, text) to anon, authenticated;
grant execute on function public.uchat_admin_delete_all_non_admin_users() to anon, authenticated;

-- ============================================================================
-- UChat v5 Atomic Server-Side Login & UChat Web Login Alerts (100% Reliable)
-- ============================================================================

create or replace function public.uchat_extract_request_ip()
returns text
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  v_headers jsonb;
  v_raw text;
begin
  v_headers := nullif(current_setting('request.headers', true), '')::jsonb;
  if v_headers is null then return ''; end if;
  v_raw := coalesce(
    nullif(trim(v_headers ->> 'cf-connecting-ip'), ''),
    nullif(trim(v_headers ->> 'x-real-ip'), ''),
    nullif(trim(split_part(coalesce(v_headers ->> 'x-forwarded-for', ''), ',', 1)), '')
  );
  return left(coalesce(v_raw, ''), 64);
exception when others then
  return '';
end;
$$;

-- Ensure Service Notification alerts also unarchive & unhide the chat in chat_prefs
create or replace function public.uchat_deliver_system_or_privileged_dm(
  p_sender_id text,
  p_recipient_id text,
  p_text text
)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_sender record;
  v_recipient record;
  v_uid_a text;
  v_uid_b text;
  v_conv_id text;
  v_members text[];
  v_names jsonb;
  v_usernames jsonb;
  v_now timestamptz := now();
  v_preview text;
begin
  if p_sender_id = 'uchat_service_notification' then
    perform set_config('uchat.bypass_admin_guard', '1', true);
    insert into public.profiles (
      id, username, username_lower, display_name, display_name_lower,
      about, avatar_url, online, discoverable, show_last_seen, show_online,
      show_about, show_profile_photo, show_birthday, read_receipts,
      is_admin, is_affiliate, is_service_account, no_one_can_reply, is_blocked,
      created_at, updated_at
    ) values (
      'uchat_service_notification', '', '', 'Service Notification', 'service notification',
      'Official UChat notification', '__uchat_service_logo__', false, false, false, false,
      false, true, false, false,
      false, false, true, true, false,
      v_now, v_now
    )
    on conflict (id) do update
      set display_name = 'Service Notification',
          display_name_lower = 'service notification',
          username = '',
          username_lower = '',
          about = 'Official UChat notification',
          avatar_url = '__uchat_service_logo__',
          online = false,
          discoverable = false,
          show_last_seen = false,
          show_online = false,
          show_about = false,
          is_service_account = true,
          no_one_can_reply = true,
          updated_at = v_now;
  end if;

  select id, username, display_name, avatar_url into v_sender
  from public.profiles where id = p_sender_id limit 1;
  if v_sender is null then raise exception 'Sender profile not found.'; end if;

  select id, username, display_name, avatar_url into v_recipient
  from public.profiles where id = p_recipient_id limit 1;
  if v_recipient is null then raise exception 'Recipient profile not found.'; end if;

  if p_sender_id <= p_recipient_id then
    v_uid_a := p_sender_id; v_uid_b := p_recipient_id;
  else
    v_uid_a := p_recipient_id; v_uid_b := p_sender_id;
  end if;

  v_conv_id := 'direct_' || v_uid_a || '_' || v_uid_b;
  v_members := array[v_uid_a, v_uid_b];
  v_names := jsonb_build_object(
    p_sender_id, coalesce(nullif(v_sender.display_name, ''), nullif(v_sender.username, ''), 'Service Notification'),
    p_recipient_id, coalesce(nullif(v_recipient.display_name, ''), v_recipient.username)
  );
  v_usernames := jsonb_build_object(
    p_sender_id, coalesce(v_sender.username, ''),
    p_recipient_id, coalesce(v_recipient.username, '')
  );
  v_preview := left(regexp_replace(coalesce(p_text, ''), '\[/?(b|i|u|s)\]|\[color=#[0-9A-Fa-f]{6}\]|\[/color\]', '', 'gi'), 140);

  insert into public.conversations (
    id, kind, member_uids, admin_uids, title, description,
    member_names, member_usernames,
    last_message_text, last_message_type, last_message_sender_id, last_message_at,
    created_by, created_at, updated_at
  ) values (
    v_conv_id, 'direct', v_members, array[p_sender_id], '', '',
    v_names, v_usernames,
    v_preview, 'text', p_sender_id, v_now,
    p_sender_id, v_now, v_now
  )
  on conflict (id) do update
    set member_names = public.conversations.member_names || excluded.member_names,
        member_usernames = public.conversations.member_usernames || excluded.member_usernames,
        last_message_text = excluded.last_message_text,
        last_message_type = 'text',
        last_message_sender_id = p_sender_id,
        last_message_at = v_now,
        updated_at = v_now;

  perform set_config('uchat.bypass_no_reply_guard', '1', true);
  insert into public.messages (
    conversation_id, sender_id, sender_name, member_uids,
    message_type, text, delivered_to, read_by, created_at, updated_at
  ) values (
    v_conv_id, p_sender_id,
    coalesce(nullif(v_sender.display_name, ''), nullif(v_sender.username, ''), 'Service Notification'),
    v_members, 'text', left(trim(coalesce(p_text, '')), 4000),
    array[p_sender_id], array[p_sender_id], v_now, v_now
  );

  insert into public.chat_prefs (owner_id, conversation_id, unread_count, hidden, archived, created_at, updated_at)
  values (p_recipient_id, v_conv_id, 1, false, false, v_now, v_now)
  on conflict (owner_id, conversation_id) do update
    set unread_count = public.chat_prefs.unread_count + 1,
        hidden = false,
        archived = false,
        updated_at = v_now;

  insert into public.chat_prefs (owner_id, conversation_id, unread_count, hidden, archived, created_at, updated_at)
  values (p_sender_id, v_conv_id, 0, false, false, v_now, v_now)
  on conflict (owner_id, conversation_id) do update
    set hidden = false,
        archived = false,
        updated_at = v_now;

  return v_conv_id;
end;
$$;

-- Atomic Login Alert inside uchat_signin (works for new APK, old APK, and any client!)
drop function if exists public.uchat_signin(text, text);
drop function if exists public.uchat_signin(text, text, text, text, text, text, text, text);
create or replace function public.uchat_signin(
  p_username text,
  p_password text,
  p_device_id text default '',
  p_device_name text default 'Android Device',
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_password text := coalesce(p_password, '');
  v_account record;
  v_display_name text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 80);
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_req_ip text := public.uchat_extract_request_ip();
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_msg text;
begin
  if v_username = '' or v_password = '' then
    raise exception 'Please enter both your @username and password.';
  end if;

  select user_id, username_lower, password_hash into v_account
  from public.user_accounts where username_lower = v_username limit 1;

  if v_account is null or v_account.password_hash <> crypt(v_password, v_account.password_hash) then
    raise exception 'Invalid @username or password.';
  end if;

  delete from public.user_sessions where user_id = v_account.user_id and expires_at <= v_now;

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, device_name, device_type, platform, last_active_at, expires_at, created_at)
  values (v_token_hash, v_account.user_id, v_dev_name, 'mobile', 'Android', v_now, v_now + interval '90 days', v_now);

  if v_dev_id <> '' then
    insert into public.user_device_logins (user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at)
    values (v_account.user_id, v_dev_id, v_dev_name, v_ip, v_loc, v_now, v_now)
    on conflict (user_id, device_id) do update
      set device_name = excluded.device_name,
          ip_address = excluded.ip_address,
          location = excluded.location,
          last_seen_at = v_now;
  end if;

  if v_account.user_id <> 'uchat_service_notification' then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;
    perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_account.user_id, v_msg);
  end if;

  select display_name into v_display_name from public.profiles where id = v_account.user_id limit 1;

  return jsonb_build_object(
    'user_id', v_account.user_id,
    'username', v_account.username_lower,
    'display_name', coalesce(v_display_name, v_account.username_lower),
    'session_token', v_token,
    'login_alert_sent', true
  );
end;
$$;

-- Upgrade uchat_approve_qr_link with IP header fallback & web_alert_sent flag
drop function if exists public.uchat_approve_qr_link(text, text);
drop function if exists public.uchat_approve_qr_link(text, text, text, text, text, text);
create or replace function public.uchat_approve_qr_link(
  p_code text,
  p_custom_device_name text default null,
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_raw text := trim(coalesce(p_code, ''));
  v_qr_hash text := encode(digest(convert_to(lower(v_raw), 'UTF8'), 'sha256'), 'hex');
  v_pair_clean text := upper(regexp_replace(v_raw, '[^A-Za-z0-9]', '', 'g'));
  v_pair_hash text := encode(digest(convert_to(v_pair_clean, 'UTF8'), 'sha256'), 'hex');
  v_req record;
  v_session_id uuid := gen_random_uuid();
  v_session_token text := encode(gen_random_bytes(32), 'hex');
  v_session_hash text;
  v_device_label text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_req_ip text := public.uchat_extract_request_ip();
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_msg text;
begin
  if v_uid is null then raise exception 'Please sign in to UChat on your phone before linking a device.'; end if;
  if v_raw = '' then raise exception 'Invalid QR code or pairing code.'; end if;

  delete from public.qr_link_requests where expires_at <= v_now;

  select * into v_req from public.qr_link_requests
  where (qr_code_hash = v_qr_hash or pairing_code_hash = v_pair_hash)
    and status = 'pending' and expires_at > v_now
  limit 1 for update;

  if v_req is null then
    raise exception 'QR code expired or already used. Refresh the QR code on UChat Web and scan again.';
  end if;

  v_device_label := coalesce(
    nullif(left(trim(regexp_replace(coalesce(p_custom_device_name, ''), '[[:cntrl:]]', '', 'g')), 60), ''),
    v_req.device_name
  );
  v_session_hash := encode(digest(convert_to(v_session_token, 'UTF8'), 'sha256'), 'hex');

  insert into public.user_sessions (id, token_hash, user_id, device_name, device_type, platform, last_active_at, expires_at, created_at)
  values (v_session_id, v_session_hash, v_uid, v_device_label, 'web', v_req.platform, v_now, v_now + interval '30 days', v_now);

  update public.qr_link_requests
  set status = 'approved', approved_user_id = v_uid, approved_session_id = v_session_id,
      issued_token = v_session_token, device_name = v_device_label, expires_at = v_now + interval '60 seconds'
  where qr_code_hash = v_req.qr_code_hash;

  v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected on UChat Web.\n\n'
    || '📅 Date: ' || v_date || E'\n'
    || '🕒 Time: ' || v_time || E'\n'
    || '🌐 IP Address: ' || v_ip || E'\n'
    || '💻 Device: ' || v_device_label || E' (UChat Web)\n'
    || '📍 Location: ' || v_loc;
  perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_uid, v_msg);

  return jsonb_build_object(
    'id', v_session_id,
    'device_name', v_device_label,
    'device_type', 'web',
    'platform', v_req.platform,
    'last_active_at', v_now,
    'created_at', v_now,
    'expires_at', v_now + interval '30 days',
    'is_current', false,
    'web_alert_sent', true
  );
end;
$$;

-- Upgrade uchat_web_claim_qr as a guaranteed fallback alert when UChat Web claims the session
drop function if exists public.uchat_web_claim_qr(text, text);
drop function if exists public.uchat_web_claim_qr(text, text, text, text, text, text);
create or replace function public.uchat_web_claim_qr(
  p_qr_code text,
  p_poll_secret text,
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_qr_hash text := encode(digest(convert_to(lower(trim(coalesce(p_qr_code, ''))), 'UTF8'), 'sha256'), 'hex');
  v_secret_hash text := encode(digest(convert_to(trim(coalesce(p_poll_secret, '')), 'UTF8'), 'sha256'), 'hex');
  v_req record;
  v_profile record;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_req_ip text := public.uchat_extract_request_ip();
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_conv_id text;
  v_already_alerted boolean := false;
  v_msg text;
begin
  select * into v_req
  from public.qr_link_requests
  where qr_code_hash = v_qr_hash
    and poll_secret_hash = v_secret_hash
  limit 1
  for update;

  if v_req is null or v_req.expires_at <= v_now or v_req.status = 'claimed' then
    return jsonb_build_object('status', 'expired');
  end if;

  if v_req.status = 'pending' then
    return jsonb_build_object('status', 'pending');
  end if;

  if v_req.status = 'approved' and v_req.issued_token is not null and v_req.approved_user_id is not null then
    update public.qr_link_requests
    set status = 'claimed',
        issued_token = null
    where qr_code_hash = v_req.qr_code_hash;

    if 'uchat_service_notification' <= v_req.approved_user_id then
      v_conv_id := 'direct_uchat_service_notification_' || v_req.approved_user_id;
    else
      v_conv_id := 'direct_' || v_req.approved_user_id || '_uchat_service_notification';
    end if;

    select exists (
      select 1 from public.messages
      where conversation_id = v_conv_id
        and sender_id = 'uchat_service_notification'
        and text like '%UChat Web%'
        and created_at >= v_now - interval '60 seconds'
    ) into v_already_alerted;

    if not coalesce(v_already_alerted, false) then
      v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected on UChat Web.\n\n'
        || '📅 Date: ' || v_date || E'\n'
        || '🕒 Time: ' || v_time || E'\n'
        || '🌐 IP Address: ' || v_ip || E'\n'
        || '💻 Device: ' || coalesce(nullif(v_req.device_name, ''), 'Web Browser') || E' (UChat Web)\n'
        || '📍 Location: ' || v_loc;
      perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_req.approved_user_id, v_msg);
    end if;

    select id, username, display_name, avatar_url into v_profile
    from public.profiles
    where id = v_req.approved_user_id
    limit 1;

    return jsonb_build_object(
      'status', 'approved',
      'user_id', v_req.approved_user_id,
      'username', coalesce(v_profile.username, ''),
      'display_name', coalesce(v_profile.display_name, ''),
      'avatar_url', v_profile.avatar_url,
      'session_token', v_req.issued_token,
      'session_id', v_req.approved_session_id
    );
  end if;

  return jsonb_build_object('status', 'expired');
end;
$$;

-- Deduplicate uchat_service_record_device_login against alerts just sent by uchat_signin
drop function if exists public.uchat_service_record_device_login(text, text, text, text, text, text);
drop function if exists public.uchat_service_record_device_login(text, text, text, text, text, text, boolean);
create or replace function public.uchat_service_record_device_login(
  p_device_id text,
  p_device_name text default 'Android Device',
  p_ip_address text default 'Unavailable',
  p_location text default 'Unavailable',
  p_login_date text default '',
  p_login_time text default '',
  p_is_explicit_login boolean default false
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 80);
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_req_ip text := public.uchat_extract_request_ip();
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_has_other_device boolean := false;
  v_already_known boolean := false;
  v_active_other_sessions boolean := false;
  v_conv_id text;
  v_recent_alert boolean := false;
  v_msg text;
begin
  if v_uid is null or v_dev_id = '' or v_uid = 'uchat_service_notification' then
    return false;
  end if;

  select exists (select 1 from public.user_device_logins where user_id = v_uid and device_id = v_dev_id) into v_already_known;
  select exists (select 1 from public.user_device_logins where user_id = v_uid and device_id <> v_dev_id) into v_has_other_device;
  select (count(*) > 1) into v_active_other_sessions from public.user_sessions where user_id = v_uid and expires_at > now();

  insert into public.user_device_logins (user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at)
  values (v_uid, v_dev_id, v_dev_name, v_ip, v_loc, now(), now())
  on conflict (user_id, device_id) do update
    set device_name = excluded.device_name, ip_address = excluded.ip_address, location = excluded.location, last_seen_at = now();

  if 'uchat_service_notification' <= v_uid then
    v_conv_id := 'direct_uchat_service_notification_' || v_uid;
  else
    v_conv_id := 'direct_' || v_uid || '_uchat_service_notification';
  end if;

  if not coalesce(p_is_explicit_login, false) then
    select exists (
      select 1 from public.messages
      where conversation_id = v_conv_id
        and sender_id = 'uchat_service_notification'
        and text like 'New Login Detected%'
        and created_at >= now() - interval '20 seconds'
    ) into v_recent_alert;
    if coalesce(v_recent_alert, false) then
      return false;
    end if;
  end if;

  if coalesce(p_is_explicit_login, false) or (not v_already_known and (v_has_other_device or v_active_other_sessions)) then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;
    perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_uid, v_msg);
    return true;
  end if;

  return false;
end;
$$;

grant execute on function public.uchat_signin(text, text, text, text, text, text, text, text) to anon, authenticated;
grant execute on function public.uchat_approve_qr_link(text, text, text, text, text, text) to anon, authenticated;
grant execute on function public.uchat_web_claim_qr(text, text, text, text, text, text) to anon, authenticated;
grant execute on function public.uchat_service_record_device_login(text, text, text, text, text, text, boolean) to anon, authenticated;

notify pgrst, 'reload schema';

-- ============================================================================
-- UChat v6: Public Avatars Everywhere + Accurate UChat Web Browser Location
-- ============================================================================

-- 1. Guarantee uchat-media bucket is public so uploaded profile photos load on App & Website
insert into storage.buckets (id, name, public)
values ('uchat-media', 'uchat-media', true)
on conflict (id) do update set public = true;

drop policy if exists "uchat_media_public_read" on storage.objects;
create policy "uchat_media_public_read" on storage.objects
  for select to public using (bucket_id = 'uchat-media');

-- 2. Normalize any legacy raw-base64 profile photos to browser-compatible data URIs
update public.profiles
set avatar_url = 'data:image/jpeg;base64,' || regexp_replace(avatar_url, '\s+', '', 'g'),
    updated_at = now()
where avatar_url is not null
  and length(trim(avatar_url)) > 64
  and avatar_url !~* '^(https?://|data:image/|uchat://|__)';

-- 3. Store UChat Web browser's real IP & location directly on qr_link_requests
alter table public.qr_link_requests
  add column if not exists web_ip_address text default '',
  add column if not exists web_location text default '';

drop function if exists public.uchat_web_create_qr(text, text);
drop function if exists public.uchat_web_create_qr(text, text, text, text);
create or replace function public.uchat_web_create_qr(
  p_device_name text default 'Web Browser',
  p_platform text default 'Web',
  p_ip_address text default '',
  p_location text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_qr_code text := encode(gen_random_bytes(24), 'hex');
  v_poll_secret text := encode(gen_random_bytes(32), 'hex');
  v_alphabet text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  v_raw_bytes bytea := gen_random_bytes(8);
  v_pairing_clean text := '';
  v_pairing_display text;
  v_device text := left(coalesce(nullif(trim(regexp_replace(coalesce(p_device_name, ''), '[[:cntrl:]]', '', 'g')), ''), 'Web Browser'), 60);
  v_platform text := left(coalesce(nullif(trim(regexp_replace(coalesce(p_platform, ''), '[[:cntrl:]]', '', 'g')), ''), 'Web'), 40);
  v_req_ip text := public.uchat_extract_request_ip();
  v_web_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), ''), 64);
  v_web_loc text := left(coalesce(nullif(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), ''), 120);
  v_expires timestamptz := now() + interval '120 seconds';
  i int;
begin
  delete from public.qr_link_requests where expires_at <= now() or status = 'claimed';

  for i in 0..7 loop
    v_pairing_clean := v_pairing_clean || substr(v_alphabet, (get_byte(v_raw_bytes, i) % length(v_alphabet)) + 1, 1);
  end loop;
  v_pairing_display := substr(v_pairing_clean, 1, 4) || '-' || substr(v_pairing_clean, 5, 4);

  insert into public.qr_link_requests (
    qr_code_hash, pairing_code_hash, poll_secret_hash,
    device_name, platform, web_ip_address, web_location,
    status, expires_at, created_at
  ) values (
    encode(digest(convert_to(v_qr_code, 'UTF8'), 'sha256'), 'hex'),
    encode(digest(convert_to(v_pairing_clean, 'UTF8'), 'sha256'), 'hex'),
    encode(digest(convert_to(v_poll_secret, 'UTF8'), 'sha256'), 'hex'),
    v_device, v_platform, v_web_ip, v_web_loc,
    'pending', v_expires, now()
  );

  return jsonb_build_object(
    'qr_code', v_qr_code,
    'pairing_code', v_pairing_display,
    'poll_secret', v_poll_secret,
    'device_name', v_device,
    'platform', v_platform,
    'expires_at', v_expires
  );
end;
$$;

-- 4. Prefer the UChat Web browser's IP & location in uchat_approve_qr_link
drop function if exists public.uchat_approve_qr_link(text, text);
drop function if exists public.uchat_approve_qr_link(text, text, text, text, text, text);
create or replace function public.uchat_approve_qr_link(
  p_code text,
  p_custom_device_name text default null,
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_raw text := trim(coalesce(p_code, ''));
  v_qr_hash text := encode(digest(convert_to(lower(v_raw), 'UTF8'), 'sha256'), 'hex');
  v_req record;
  v_session_id uuid := gen_random_uuid();
  v_session_token text := encode(gen_random_bytes(32), 'hex');
  v_session_hash text;
  v_device_label text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_req_ip text := public.uchat_extract_request_ip();
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_ip text;
  v_loc text;
  v_msg text;
begin
  if v_uid is null then raise exception 'Please sign in to UChat on your phone before linking a device.'; end if;
  if v_raw = '' or v_raw !~* '^[a-f0-9]{32,64}$' then raise exception 'Invalid UChat Web QR code. Please scan the QR code on web-uchat.pages.dev.'; end if;

  delete from public.qr_link_requests where expires_at <= v_now;

  select * into v_req from public.qr_link_requests
  where qr_code_hash = v_qr_hash
    and status = 'pending' and expires_at > v_now
  limit 1 for update;

  if v_req is null then
    raise exception 'QR code expired or already used. Refresh the QR code on UChat Web and scan again.';
  end if;

  v_device_label := coalesce(
    nullif(left(trim(regexp_replace(coalesce(p_custom_device_name, ''), '[[:cntrl:]]', '', 'g')), 60), ''),
    v_req.device_name
  );
  v_session_hash := encode(digest(convert_to(v_session_token, 'UTF8'), 'sha256'), 'hex');

  insert into public.user_sessions (id, token_hash, user_id, device_name, device_type, platform, last_active_at, expires_at, created_at)
  values (v_session_id, v_session_hash, v_uid, v_device_label, 'web', v_req.platform, v_now, v_now + interval '30 days', v_now);

  update public.qr_link_requests
  set status = 'approved', approved_user_id = v_uid, approved_session_id = v_session_id,
      issued_token = v_session_token, device_name = v_device_label, expires_at = v_now + interval '60 seconds'
  where qr_code_hash = v_req.qr_code_hash;

  v_ip := left(coalesce(
    nullif(nullif(trim(coalesce(v_req.web_ip_address, '')), ''), 'Unavailable'),
    nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'),
    nullif(v_req_ip, ''),
    'Unavailable'
  ), 64);
  v_loc := left(coalesce(
    nullif(nullif(trim(coalesce(v_req.web_location, '')), ''), 'Unavailable'),
    nullif(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'),
    'Unavailable'
  ), 120);

  v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected on UChat Web.\n\n'
    || '📅 Date: ' || v_date || E'\n'
    || '🕒 Time: ' || v_time || E'\n'
    || '🌐 IP Address: ' || v_ip || E'\n'
    || '💻 Device: ' || v_device_label || E' (UChat Web)\n'
    || '📍 Location: ' || v_loc;
  perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_uid, v_msg);

  return jsonb_build_object(
    'id', v_session_id,
    'device_name', v_device_label,
    'device_type', 'web',
    'platform', v_req.platform,
    'last_active_at', v_now,
    'created_at', v_now,
    'expires_at', v_now + interval '30 days',
    'is_current', false,
    'web_alert_sent', true
  );
end;
$$;

grant execute on function public.uchat_web_create_qr(text, text, text, text) to anon, authenticated;
grant execute on function public.uchat_approve_qr_link(text, text, text, text, text, text) to anon, authenticated;

-- ============================================================================
-- UChat v7: Complete Global Purge (All Conversations, Images, Text, Voice & Media),
-- Traceless Message Deletion, Storage API Media Listing, and Strict Read-Only Guard
-- ============================================================================

-- 1. Ensure Storage bucket policies allow the app & UChat Web to delete chat media via Storage API
--    (Supabase blocks direct SQL DELETE on storage.objects via storage.protect_delete())
drop policy if exists "uchat_media_public_read" on storage.objects;
create policy "uchat_media_public_read" on storage.objects
  for select to public using (bucket_id = 'uchat-media');
drop policy if exists "uchat_media_auth_delete" on storage.objects;
create policy "uchat_media_auth_delete" on storage.objects
  for delete to anon, authenticated using (bucket_id = 'uchat-media');

-- 2. Immediately delete ALL messages (text, images, voice, documents, stickers),
--    chat preferences, web history sync batches, and conversations across ALL accounts
--    (including @UChat Admin, Service Notification, Affiliates, and regular users)
delete from public.messages;
delete from public.chat_prefs;
delete from public.history_sync_batches;
delete from public.conversations;

-- 3. Ensure RLS allows members & admins to delete conversations and messages cleanly
drop policy if exists "conversations_delete_member" on public.conversations;
create policy "conversations_delete_member" on public.conversations
  for delete to anon, authenticated
  using (public.uchat_uid() = any(member_uids) or public.uchat_is_admin(public.uchat_uid()));

drop policy if exists "messages_delete_sender" on public.messages;
create policy "messages_delete_sender" on public.messages
  for delete to anon, authenticated
  using (
    public.uchat_uid() = sender_id
    or public.uchat_uid() = any(member_uids)
    or public.uchat_is_admin(public.uchat_uid())
  );

-- 4. RPC: List all chat media object paths in uchat-media (excluding avatars & channels)
--    so Android App and UChat Web can delete them cleanly via Supabase Storage REST API
create or replace function public.uchat_list_chat_media_paths()
returns text[]
language sql
stable
security definer
set search_path = public, storage, extensions
as $$
  select coalesce(array_agg(o.name), '{}'::text[])
  from storage.objects o
  where o.bucket_id = 'uchat-media'
    and coalesce(o.name, '') <> ''
    and o.name !~* '(^|/)(avatars|channels|channel_posts)/';
$$;

grant execute on function public.uchat_list_chat_media_paths() to anon, authenticated;

-- 5. RPC: Permanently delete all conversations, messages, chat preferences, and sync batches
create or replace function public.uchat_admin_delete_all_conversations()
returns int
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_conv_count int := 0;
  v_msg_count int := 0;
begin
  delete from public.messages;
  get diagnostics v_msg_count = row_count;

  delete from public.chat_prefs;
  delete from public.history_sync_batches;

  delete from public.conversations;
  get diagnostics v_conv_count = row_count;

  return v_conv_count + v_msg_count;
end;
$$;

grant execute on function public.uchat_admin_delete_all_conversations() to anon, authenticated;

-- 6. RPC: Traceless message deletion (clears message content & restores conversation preview
--    to previous remaining message with zero "This message was deleted" container;
--    attached Storage media is removed by the client via Supabase Storage API)
create or replace function public.uchat_delete_message_traceless(
  p_conversation_id text,
  p_message_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = public, extensions
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_msg record;
  v_prev record;
  v_preview text := '';
  v_type text := 'text';
  v_sender text := '';
  v_at timestamptz := now();
begin
  select id, conversation_id, sender_id, media_url
  into v_msg
  from public.messages
  where id = p_message_id and conversation_id = p_conversation_id
  limit 1;

  if v_msg is null then
    return false;
  end if;

  if v_uid is not null and v_msg.sender_id <> v_uid
     and not exists (
       select 1 from public.messages m2
       where m2.id = p_message_id and v_uid = any(m2.member_uids)
     )
     and not public.uchat_is_admin(v_uid) then
    return false;
  end if;

  delete from public.messages
  where id = p_message_id and conversation_id = p_conversation_id;

  select id, sender_id, message_type, text, media_name, contact_name, created_at
  into v_prev
  from public.messages
  where conversation_id = p_conversation_id
    and id <> p_message_id
    and coalesce(deleted, false) = false
    and coalesce(text, '') <> 'This message was deleted'
  order by created_at desc
  limit 1;

  if v_prev is not null then
    v_type := coalesce(v_prev.message_type, 'text');
    v_sender := coalesce(v_prev.sender_id, '');
    v_at := coalesce(v_prev.created_at, now());
    v_preview := case v_type
      when 'image' then case when coalesce(v_prev.text, '') <> '' then '📷 ' || v_prev.text else '📷 Photo' end
      when 'voice' then '🎤 Voice message'
      when 'audio' then '🎵 ' || coalesce(nullif(v_prev.media_name, ''), 'Audio')
      when 'document' then '📄 ' || coalesce(nullif(v_prev.media_name, ''), 'Document')
      when 'sticker' then '😊 Sticker'
      when 'location' then '📍 Location'
      when 'contact' then '👤 ' || coalesce(nullif(v_prev.contact_name, ''), 'Contact')
      else left(regexp_replace(coalesce(v_prev.text, ''), '\[/?(b|i|u|s)\]|\[color=#[0-9A-Fa-f]{6}\]|\[/color\]', '', 'gi'), 140)
    end;
  end if;

  update public.conversations
  set last_message_text = v_preview,
      last_message_type = v_type,
      last_message_sender_id = v_sender,
      last_message_at = v_at,
      updated_at = now()
  where id = p_conversation_id;

  return true;
end;
$fn$;

grant execute on function public.uchat_delete_message_traceless(text, uuid) to anon, authenticated;

-- 7. Strict Server-Side Guard: No one can send messages or media to
--    UChat Service Notification, @UChat Admin, or any UChat Affiliate account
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
          raise exception 'You cannot send messages to this official or affiliate account';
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

-- ============================================================================
-- UChat v8: Public Profile Preview (/u/<username>) & Admin APK Release Hosting
-- ============================================================================

-- 1. Ensure uchat-media bucket allows APK binary uploads & never purges releases/
update storage.buckets
set public = true,
    allowed_mime_types = null
where id = 'uchat-media';

drop policy if exists "uchat_media_public_read" on storage.objects;
create policy "uchat_media_public_read" on storage.objects
  for select to public using (bucket_id = 'uchat-media');

drop policy if exists "uchat_media_auth_upload" on storage.objects;
create policy "uchat_media_auth_upload" on storage.objects
  for insert to anon, authenticated
  with check (
    bucket_id = 'uchat-media'
    and (
      name !~* '^releases/'
      or public.uchat_is_admin(public.uchat_uid())
    )
  );

drop policy if exists "uchat_media_auth_update" on storage.objects;
create policy "uchat_media_auth_update" on storage.objects
  for update to anon, authenticated
  using (
    bucket_id = 'uchat-media'
    and (
      name !~* '^releases/'
      or public.uchat_is_admin(public.uchat_uid())
    )
  )
  with check (
    bucket_id = 'uchat-media'
    and (
      name !~* '^releases/'
      or public.uchat_is_admin(public.uchat_uid())
    )
  );

drop policy if exists "uchat_media_auth_delete" on storage.objects;
create policy "uchat_media_auth_delete" on storage.objects
  for delete to anon, authenticated
  using (
    bucket_id = 'uchat-media'
    and (
      name !~* '^releases/'
      or public.uchat_is_admin(public.uchat_uid())
    )
  );

-- Exclude releases/ from chat media cleanup RPC so uploaded APKs are never purged
create or replace function public.uchat_list_chat_media_paths()
returns text[]
language sql
stable
security definer
set search_path = public, storage, extensions
as $fn$
  select coalesce(array_agg(o.name), '{}'::text[])
  from storage.objects o
  where o.bucket_id = 'uchat-media'
    and coalesce(o.name, '') <> ''
    and o.name !~* '(^|/)(avatars|channels|channel_posts|releases)/';
$fn$;

grant execute on function public.uchat_list_chat_media_paths() to anon, authenticated;

-- 2. Public Profile Preview RPC for shared links (https://uchatsocial.pages.dev/u/<username>)
--    Returns ONLY safe public preview fields (name, username, avatar, join date, bio if allowed, badges)
create or replace function public.uchat_public_profile_preview(p_username text)
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $fn$
declare
  v_clean text := lower(regexp_replace(trim(coalesce(p_username, '')), '^@+', ''));
  v_row record;
begin
  if v_clean = '' or length(v_clean) > 40 then
    return null;
  end if;

  select
    p.id,
    p.username,
    p.username_lower,
    p.display_name,
    p.avatar_url,
    p.about,
    p.show_about,
    p.created_at,
    coalesce(p.is_admin, false) as is_admin,
    coalesce(p.is_affiliate, false) as is_affiliate,
    coalesce(p.is_service_account, false) as is_service_account,
    coalesce(p.is_blocked, false) as is_blocked
  into v_row
  from public.profiles p
  where p.username_lower = v_clean
  limit 1;

  if v_row is null or v_row.is_blocked then
    return null;
  end if;

  return jsonb_build_object(
    'username', v_row.username,
    'username_lower', v_row.username_lower,
    'display_name', v_row.display_name,
    'avatar_url', coalesce(v_row.avatar_url, ''),
    'about', case when coalesce(v_row.show_about, true) then coalesce(v_row.about, '') else '' end,
    'joined_at', v_row.created_at,
    'is_admin', (v_row.is_admin or v_row.username_lower = 'uchat'),
    'is_affiliate', v_row.is_affiliate,
    'is_service_account', (v_row.is_service_account or v_row.id = 'uchat_service_notification')
  );
end;
$fn$;

grant execute on function public.uchat_public_profile_preview(text) to anon, authenticated;

-- 3. App Releases table for latest Android APK hosted on uchatsocial.pages.dev
create table if not exists public.app_releases (
  id text primary key default 'latest',
  version_name text not null,
  build_number integer not null default 1,
  file_name text not null default 'uchat-latest.apk',
  file_size_bytes bigint not null default 0,
  download_url text not null,
  storage_path text not null default 'releases/uchat-latest.apk',
  release_notes text not null default '',
  uploaded_by text,
  updated_at timestamptz not null default now()
);

alter table public.app_releases enable row level security;

drop policy if exists "app_releases_public_select" on public.app_releases;
create policy "app_releases_public_select" on public.app_releases
  for select to anon, authenticated using (true);

grant select on public.app_releases to anon, authenticated;

-- Public RPC to fetch the latest published APK release metadata
create or replace function public.uchat_get_latest_apk_release()
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $fn$
declare
  v_rel record;
begin
  select * into v_rel
  from public.app_releases
  where id = 'latest'
  limit 1;

  if v_rel is null then
    return null;
  end if;

  return jsonb_build_object(
    'version_name', v_rel.version_name,
    'build_number', v_rel.build_number,
    'file_name', v_rel.file_name,
    'file_size_bytes', v_rel.file_size_bytes,
    'download_url', v_rel.download_url,
    'storage_path', v_rel.storage_path,
    'release_notes', v_rel.release_notes,
    'updated_at', v_rel.updated_at
  );
end;
$fn$;

grant execute on function public.uchat_get_latest_apk_release() to anon, authenticated;

-- Admin-only RPC to publish/update the latest APK metadata after uploading to Storage
create or replace function public.uchat_admin_publish_apk_release(
  p_version_name text,
  p_build_number integer,
  p_file_name text,
  p_file_size_bytes bigint,
  p_download_url text,
  p_storage_path text default 'releases/uchat-latest.apk',
  p_release_notes text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $fn$
declare
  v_uid text := public.uchat_uid();
  v_ver text := left(trim(coalesce(p_version_name, '')), 40);
  v_file text := left(trim(coalesce(p_file_name, 'uchat-latest.apk')), 160);
  v_url text := trim(coalesce(p_download_url, ''));
  v_path text := trim(coalesce(p_storage_path, 'releases/uchat-latest.apk'));
  v_notes text := left(trim(coalesce(p_release_notes, '')), 1000);
  v_now timestamptz := now();
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can publish APK releases.';
  end if;

  if v_ver = '' then
    raise exception 'Please enter a valid version name (e.g., 1.15).';
  end if;

  if v_url = '' or v_url !~* '^https?://' then
    raise exception 'Invalid APK download URL.';
  end if;

  insert into public.app_releases (
    id, version_name, build_number, file_name, file_size_bytes,
    download_url, storage_path, release_notes, uploaded_by, updated_at
  )
  values (
    'latest',
    v_ver,
    greatest(coalesce(p_build_number, 1), 1),
    coalesce(nullif(v_file, ''), 'uchat-latest.apk'),
    greatest(coalesce(p_file_size_bytes, 0), 0),
    v_url,
    coalesce(nullif(v_path, ''), 'releases/uchat-latest.apk'),
    v_notes,
    v_uid,
    v_now
  )
  on conflict (id) do update
    set version_name = excluded.version_name,
        build_number = excluded.build_number,
        file_name = excluded.file_name,
        file_size_bytes = excluded.file_size_bytes,
        download_url = excluded.download_url,
        storage_path = excluded.storage_path,
        release_notes = excluded.release_notes,
        uploaded_by = excluded.uploaded_by,
        updated_at = excluded.updated_at;

  return public.uchat_get_latest_apk_release();
end;
$fn$;

grant execute on function public.uchat_admin_publish_apk_release(text, integer, text, bigint, text, text, text) to anon, authenticated;

-- ============================================================================
-- UChat v9: Protect Conversations from Accidental Purge & Confirm Welcome Delivery
-- ============================================================================

-- 1. Restrict uchat_admin_delete_all_conversations strictly to verified UChat admins
create or replace function public.uchat_admin_delete_all_conversations()
returns int
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_conv_count int := 0;
  v_msg_count int := 0;
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can delete all conversations.';
  end if;

  delete from public.messages;
  get diagnostics v_msg_count = row_count;

  delete from public.chat_prefs;
  delete from public.history_sync_batches;

  delete from public.conversations;
  get diagnostics v_conv_count = row_count;

  return v_conv_count + v_msg_count;
end;
$$;

grant execute on function public.uchat_admin_delete_all_conversations() to anon, authenticated;

-- 2. Return welcome_sent = true from uchat_signup so clients know delivery succeeded atomically
create or replace function public.uchat_signup(p_username text, p_display_name text, p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := trim(coalesce(p_display_name, ''));
  v_password text := coalesce(p_password, '');
  v_user_id text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_welcome_text text;
begin
  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;
  if length(v_display_name) < 1 or length(v_display_name) > 60 then
    raise exception 'Display name must be between 1 and 60 characters.';
  end if;
  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Password must be at least 6 characters.';
  end if;
  if exists (select 1 from public.reserved_usernames where username_lower = v_username) then
    raise exception 'Username @% is not available.', v_username;
  end if;
  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username) then
    raise exception 'Username @% is not available. Pick another or switch to Sign In.', v_username;
  end if;

  v_user_id := 'usr_' || encode(gen_random_bytes(12), 'hex');
  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_now);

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

grant execute on function public.uchat_signup(text, text, text) to anon, authenticated;

-- ============================================================================
-- UChat v10: Exclusive Early Tester IDs, Per-Account APK Invite Links &
-- Hardware Single-Device Locking (Zero impact on main app users)
-- ============================================================================

create table if not exists public.tester_accounts (
  user_id text primary key references public.user_accounts(user_id) on delete cascade,
  username_lower text not null unique,
  display_name text not null,
  invite_token text not null unique default encode(gen_random_bytes(18), 'hex'),
  note text not null default '',
  custom_apk_url text not null default '',
  bound_device_hash text,
  bound_device_name text not null default '',
  bound_at timestamptz,
  download_count integer not null default 0,
  last_downloaded_at timestamptz,
  login_count integer not null default 0,
  last_login_at timestamptz,
  blocked_attempts integer not null default 0,
  last_blocked_device text not null default '',
  last_blocked_at timestamptz,
  is_revoked boolean not null default false,
  created_by text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_tester_accounts_invite_token on public.tester_accounts (invite_token);
create index if not exists idx_tester_accounts_created_at on public.tester_accounts (created_at desc);

-- Strictly lock down direct table access; all reads/writes go through SECURITY DEFINER RPCs
alter table public.tester_accounts enable row level security;
revoke all on public.tester_accounts from anon, authenticated;

-- 1. Public RPC to fetch the global Exclusive Tester APK release (id = 'tester', fallback to 'latest')
create or replace function public.uchat_get_tester_apk_release()
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  v_rel record;
begin
  select * into v_rel
  from public.app_releases
  where id = 'tester'
  limit 1;

  if v_rel is null then
    select * into v_rel
    from public.app_releases
    where id = 'latest'
    limit 1;
  end if;

  if v_rel is null then
    return null;
  end if;

  return jsonb_build_object(
    'id', v_rel.id,
    'version_name', v_rel.version_name,
    'build_number', v_rel.build_number,
    'file_name', v_rel.file_name,
    'file_size_bytes', v_rel.file_size_bytes,
    'download_url', v_rel.download_url,
    'storage_path', v_rel.storage_path,
    'release_notes', v_rel.release_notes,
    'updated_at', v_rel.updated_at
  );
end;
$$;

grant execute on function public.uchat_get_tester_apk_release() to anon, authenticated;

-- 2. Admin-only RPC to configure the Exclusive Tester APK download URL (stored under app_releases.id = 'tester')
create or replace function public.uchat_admin_set_tester_apk_release(
  p_download_url text,
  p_version_name text default 'Tester',
  p_release_notes text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid text := public.uchat_uid();
  v_url text := trim(coalesce(p_download_url, ''));
  v_ver text := left(coalesce(nullif(trim(coalesce(p_version_name, '')), ''), 'Tester'), 40);
  v_notes text := left(trim(coalesce(p_release_notes, '')), 1000);
  v_now timestamptz := now();
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can configure the Exclusive Tester APK link.';
  end if;

  if v_url = '' or v_url !~* '^https?://' then
    raise exception 'Please enter a valid https:// APK download URL.';
  end if;

  insert into public.app_releases (
    id, version_name, build_number, file_name, file_size_bytes,
    download_url, storage_path, release_notes, uploaded_by, updated_at
  )
  values (
    'tester',
    v_ver,
    1,
    'uchat-exclusive-tester.apk',
    0,
    v_url,
    'releases/uchat-exclusive-tester.apk',
    v_notes,
    v_uid,
    v_now
  )
  on conflict (id) do update
    set version_name = excluded.version_name,
        download_url = excluded.download_url,
        release_notes = excluded.release_notes,
        uploaded_by = excluded.uploaded_by,
        updated_at = excluded.updated_at;

  return public.uchat_get_tester_apk_release();
end;
$$;

grant execute on function public.uchat_admin_set_tester_apk_release(text, text, text) to anon, authenticated;

-- 3. Admin-only RPC to generate a new Exclusive Tester account + unique per-account APK invite link
create or replace function public.uchat_admin_create_tester_account(
  p_username text,
  p_display_name text,
  p_password text,
  p_note text default '',
  p_custom_apk_url text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := left(coalesce(nullif(trim(coalesce(p_display_name, '')), ''), v_username), 60);
  v_password text := coalesce(p_password, '');
  v_note text := left(trim(coalesce(p_note, '')), 240);
  v_custom_url text := left(trim(coalesce(p_custom_apk_url, '')), 500);
  v_user_id text;
  v_invite_token text;
  v_now timestamptz := now();
  v_effective_apk text;
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can generate exclusive tester IDs.';
  end if;

  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Test username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;

  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Test password must be between 6 and 128 characters.';
  end if;

  if v_custom_url <> '' and v_custom_url !~* '^https?://' then
    raise exception 'Custom APK URL must start with https:// or http://.';
  end if;

  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username)
     or exists (select 1 from public.tester_accounts where username_lower = v_username) then
    raise exception 'Username @% is already in use. Choose a different test username.', v_username;
  end if;

  v_user_id := 'tst_' || encode(gen_random_bytes(12), 'hex');
  v_invite_token := encode(gen_random_bytes(18), 'hex');

  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_now);

  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, online, last_seen, created_at, updated_at
  ) values (
    v_user_id, v_username, v_username, v_display_name, lower(v_display_name),
    'UChat Exclusive Early Tester', false, v_now, v_now, v_now
  );

  insert into public.user_settings (user_id, created_at, updated_at)
  values (v_user_id, v_now, v_now)
  on conflict (user_id) do nothing;

  insert into public.tester_accounts (
    user_id, username_lower, display_name, invite_token, note, custom_apk_url,
    created_by, created_at, updated_at
  ) values (
    v_user_id, v_username, v_display_name, v_invite_token, v_note, v_custom_url,
    v_admin_uid, v_now, v_now
  );

  select coalesce(nullif(v_custom_url, ''), (select download_url from public.app_releases where id = 'tester' limit 1), (select download_url from public.app_releases where id = 'latest' limit 1), '')
  into v_effective_apk;

  return jsonb_build_object(
    'user_id', v_user_id,
    'username', v_username,
    'display_name', v_display_name,
    'invite_token', v_invite_token,
    'note', v_note,
    'custom_apk_url', v_custom_url,
    'effective_apk_url', v_effective_apk,
    'is_device_bound', false,
    'bound_device_name', '',
    'bound_at', null,
    'download_count', 0,
    'last_downloaded_at', null,
    'login_count', 0,
    'last_login_at', null,
    'blocked_attempts', 0,
    'last_blocked_device', '',
    'last_blocked_at', null,
    'is_revoked', false,
    'created_at', v_now
  );
end;
$$;

grant execute on function public.uchat_admin_create_tester_account(text, text, text, text, text) to anon, authenticated;

-- 4. Admin-only RPC to list all generated Exclusive Tester IDs with device lock & blocked share stats
create or replace function public.uchat_admin_list_tester_accounts()
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_default_apk text;
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can view exclusive tester accounts.';
  end if;

  select coalesce(
    (select download_url from public.app_releases where id = 'tester' limit 1),
    (select download_url from public.app_releases where id = 'latest' limit 1),
    ''
  ) into v_default_apk;

  return coalesce(
    (
      select jsonb_agg(
        jsonb_build_object(
          'user_id', t.user_id,
          'username', t.username_lower,
          'display_name', t.display_name,
          'invite_token', t.invite_token,
          'note', t.note,
          'custom_apk_url', t.custom_apk_url,
          'effective_apk_url', coalesce(nullif(t.custom_apk_url, ''), v_default_apk),
          'is_device_bound', (t.bound_device_hash is not null),
          'bound_device_name', t.bound_device_name,
          'bound_at', t.bound_at,
          'download_count', t.download_count,
          'last_downloaded_at', t.last_downloaded_at,
          'login_count', t.login_count,
          'last_login_at', t.last_login_at,
          'blocked_attempts', t.blocked_attempts,
          'last_blocked_device', t.last_blocked_device,
          'last_blocked_at', t.last_blocked_at,
          'is_revoked', t.is_revoked,
          'created_at', t.created_at
        )
        order by t.created_at desc
      )
      from public.tester_accounts t
    ),
    '[]'::jsonb
  );
end;
$$;

grant execute on function public.uchat_admin_list_tester_accounts() to anon, authenticated;

-- 5. Admin-only RPC to reset the registered device lock for a tester ID (forces re-login on new phone)
create or replace function public.uchat_admin_reset_tester_device(p_target_user_id text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can reset tester device locks.';
  end if;

  update public.tester_accounts
  set bound_device_hash = null,
      bound_device_name = '',
      bound_at = null,
      updated_at = now()
  where user_id = v_target;

  delete from public.user_sessions where user_id = v_target;
end;
$$;

grant execute on function public.uchat_admin_reset_tester_device(text) to anon, authenticated;

-- 6. Admin-only RPC to revoke or restore a tester ID (immediately kills active sessions on revoke)
create or replace function public.uchat_admin_set_tester_revoked(p_target_user_id text, p_revoked boolean)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can revoke or restore tester IDs.';
  end if;

  update public.tester_accounts
  set is_revoked = coalesce(p_revoked, true),
      updated_at = now()
  where user_id = v_target;

  if coalesce(p_revoked, true) then
    delete from public.user_sessions where user_id = v_target;
  end if;
end;
$$;

grant execute on function public.uchat_admin_set_tester_revoked(text, boolean) to anon, authenticated;

-- 7. Admin-only RPC to permanently delete a tester ID and its account
create or replace function public.uchat_admin_delete_tester_account(p_target_user_id text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can delete tester IDs.';
  end if;

  delete from public.user_sessions where user_id = v_target;
  delete from public.tester_accounts where user_id = v_target;
  delete from public.user_settings where user_id = v_target;
  delete from public.profiles where id = v_target;
  delete from public.user_accounts where user_id = v_target;
end;
$$;

grant execute on function public.uchat_admin_delete_tester_account(text) to anon, authenticated;

-- 8. Public Invite Lookup RPC for uchatsocial.pages.dev/test/<token> (exposes NO password or device hash)
create or replace function public.uchat_get_tester_invite(p_token text)
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  v_token text := lower(trim(coalesce(p_token, '')));
  v_row record;
  v_rel record;
  v_apk_url text;
begin
  if v_token !~ '^[a-f0-9]{16,64}$' then
    return null;
  end if;

  select * into v_row
  from public.tester_accounts
  where invite_token = v_token
  limit 1;

  if v_row is null then
    return null;
  end if;

  select * into v_rel from public.app_releases where id = 'tester' limit 1;
  if v_rel is null then
    select * into v_rel from public.app_releases where id = 'latest' limit 1;
  end if;

  v_apk_url := coalesce(nullif(v_row.custom_apk_url, ''), v_rel.download_url, '');

  return jsonb_build_object(
    'username', v_row.username_lower,
    'display_name', v_row.display_name,
    'is_claimed', (v_row.bound_device_hash is not null),
    'bound_device_name', case when v_row.bound_device_hash is not null then v_row.bound_device_name else '' end,
    'bound_at', v_row.bound_at,
    'is_revoked', v_row.is_revoked,
    'download_count', v_row.download_count,
    'apk_download_url', case when v_row.is_revoked then '' else v_apk_url end,
    'apk_version', coalesce(v_rel.version_name, 'Exclusive Tester'),
    'apk_file_name', coalesce(v_rel.file_name, 'uchat-exclusive-tester.apk'),
    'apk_size_bytes', coalesce(v_rel.file_size_bytes, 0),
    'created_at', v_row.created_at
  );
end;
$$;

grant execute on function public.uchat_get_tester_invite(text) to anon, authenticated;

-- 9. Public RPC to record when a tester taps Download on their personal invite link
create or replace function public.uchat_mark_tester_invite_downloaded(p_token text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_token text := lower(trim(coalesce(p_token, '')));
begin
  if v_token !~ '^[a-f0-9]{16,64}$' then
    return;
  end if;

  update public.tester_accounts
  set download_count = download_count + 1,
      last_downloaded_at = now(),
      updated_at = now()
  where invite_token = v_token
    and not is_revoked;
end;
$$;

grant execute on function public.uchat_mark_tester_invite_downloaded(text) to anon, authenticated;

-- 10. Harden legacy 2-arg uchat_signin so tester IDs cannot bypass hardware device binding
create or replace function public.uchat_signin(p_username text, p_password text)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
begin
  if exists (select 1 from public.tester_accounts where username_lower = v_username) then
    raise exception 'Device verification is required for this exclusive Test ID. Please sign in using the Exclusive Tester APK.';
  end if;
  return public.uchat_signin(p_username, p_password, '', 'Android Device', '', '', '', '', false);
end;
$$;

grant execute on function public.uchat_signin(text, text) to anon, authenticated;

-- 11. Upgrade uchat_signin with p_tester_only + atomic first-device lock for Exclusive Tester IDs
drop function if exists public.uchat_signin(text, text, text, text, text, text, text, text);
drop function if exists public.uchat_signin(text, text, text, text, text, text, text, text, boolean);
create or replace function public.uchat_signin(
  p_username text,
  p_password text,
  p_device_id text default '',
  p_device_name text default 'Android Device',
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default '',
  p_tester_only boolean default false
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_password text := coalesce(p_password, '');
  v_account record;
  v_tester record;
  v_display_name text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 120);
  v_dev_hash text := '';
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_req_ip text := public.uchat_extract_request_ip();
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_msg text;
begin
  if v_username = '' or v_password = '' then
    raise exception 'Please enter both your @username and password.';
  end if;

  select user_id, username_lower, password_hash into v_account
  from public.user_accounts where username_lower = v_username limit 1;

  if v_account is null or v_account.password_hash <> crypt(v_password, v_account.password_hash) then
    raise exception 'Invalid @username or password.';
  end if;

  -- Check Exclusive Early Tester registry (locks row to prevent concurrent multi-device claim race)
  select * into v_tester
  from public.tester_accounts
  where user_id = v_account.user_id
  for update;

  if coalesce(p_tester_only, false) and v_tester is null then
    raise exception 'This Exclusive Tester APK only allows admin-generated Test IDs. Regular accounts cannot sign in here.';
  end if;

  if v_tester is not null then
    if v_tester.is_revoked then
      raise exception 'This exclusive Test ID has been revoked by UChat Admin.';
    end if;

    if v_dev_id = '' then
      raise exception 'Device verification is required to sign in with an exclusive Test ID.';
    end if;

    v_dev_hash := encode(digest(convert_to(v_dev_id, 'UTF8'), 'sha256'), 'hex');

    if v_tester.bound_device_hash is null then
      -- First login: permanently register this hardware device with this Test ID
      update public.tester_accounts
      set bound_device_hash = v_dev_hash,
          bound_device_name = v_dev_name,
          bound_at = v_now,
          login_count = login_count + 1,
          last_login_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;
    elsif v_tester.bound_device_hash <> v_dev_hash then
      -- Different device attempted to reuse a shared Test ID: persist audit counter & deny login without issuing a session
      update public.tester_accounts
      set blocked_attempts = blocked_attempts + 1,
          last_blocked_device = v_dev_name,
          last_blocked_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;

      return jsonb_build_object(
        'blocked', true,
        'error', 'This Test ID is already registered to another device and cannot be shared.'
      );
    else
      -- Same registered device signing in again: allowed
      update public.tester_accounts
      set login_count = login_count + 1,
          last_login_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;
    end if;
  end if;

  delete from public.user_sessions where user_id = v_account.user_id and expires_at <= v_now;

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, device_name, device_type, platform, last_active_at, expires_at, created_at)
  values (v_token_hash, v_account.user_id, v_dev_name, 'mobile', 'Android', v_now, v_now + interval '90 days', v_now);

  if v_dev_id <> '' then
    insert into public.user_device_logins (user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at)
    values (v_account.user_id, v_dev_id, v_dev_name, v_ip, v_loc, v_now, v_now)
    on conflict (user_id, device_id) do update
      set device_name = excluded.device_name,
          ip_address = excluded.ip_address,
          location = excluded.location,
          last_seen_at = v_now;
  end if;

  if v_account.user_id <> 'uchat_service_notification' then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;
    perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_account.user_id, v_msg);
  end if;

  select display_name into v_display_name from public.profiles where id = v_account.user_id limit 1;

  return jsonb_build_object(
    'user_id', v_account.user_id,
    'username', v_account.username_lower,
    'display_name', coalesce(v_display_name, v_account.username_lower),
    'session_token', v_token,
    'login_alert_sent', true,
    'is_tester', (v_tester is not null)
  );
end;
$$;

grant execute on function public.uchat_signin(text, text, text, text, text, text, text, text, boolean) to anon, authenticated;

-- 12. Prevent Exclusive Tester accounts from bypassing single-device lock via UChat Web QR linking
create or replace function public.uchat_prevent_tester_qr_link()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if new.device_type = 'web'
     and exists (select 1 from public.tester_accounts where user_id = new.user_id) then
    raise exception 'Exclusive Test IDs are locked to a single Android device and cannot be linked to web browsers.';
  end if;
  return new;
end;
$$;

drop trigger if exists trg_prevent_tester_web_session on public.user_sessions;
create trigger trg_prevent_tester_web_session
  before insert on public.user_sessions
  for each row
  execute function public.uchat_prevent_tester_qr_link();

-- ============================================================================
-- UChat v10.1: Strict Tester Isolation, Profile Lock, Linked Devices Lock &
-- 7-Day Automatic Server Deletion (Zero impact on main app users)
-- ============================================================================

-- 1. Add 7-day expiry column to tester_accounts and backfill existing rows
alter table public.tester_accounts
  add column if not exists expires_at timestamptz;

update public.tester_accounts
set expires_at = created_at + interval '7 days'
where expires_at is null;

alter table public.tester_accounts
  alter column expires_at set default (now() + interval '7 days'),
  alter column expires_at set not null;

create index if not exists idx_tester_accounts_expires_at on public.tester_accounts (expires_at);

-- 2. Thorough internal cleanup helper for deleting a tester account everywhere
create or replace function public.uchat_delete_tester_account_internal(p_target_user_id text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_target text := trim(coalesce(p_target_user_id, ''));
begin
  if v_target = '' then
    return;
  end if;
  delete from public.history_sync_batches where user_id = v_target;
  delete from public.qr_link_requests where approved_user_id = v_target;
  delete from public.user_sessions where user_id = v_target;
  delete from public.contacts where owner_id = v_target or contact_uid = v_target;
  delete from public.blocked_users where owner_id = v_target or blocked_uid = v_target;
  delete from public.chat_prefs where owner_id = v_target;
  delete from public.followed_channels where owner_id = v_target;
  delete from public.user_settings where user_id = v_target;
  delete from public.reports where reporter_id = v_target or target_uid = v_target;
  delete from public.tester_accounts where user_id = v_target;
  delete from public.profiles where id = v_target;
  delete from public.user_accounts where user_id = v_target;
end;
$$;

revoke all on function public.uchat_delete_tester_account_internal(text) from public, anon, authenticated;

-- 3. Automatic 7-day purge of expired tester accounts (runs via pg_cron AND on auth/session/list calls)
create or replace function public.uchat_purge_expired_tester_accounts()
returns int
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid text;
  v_count int := 0;
begin
  for v_uid in
    select t.user_id
    from public.tester_accounts t
    where t.expires_at <= now()
  loop
    perform public.uchat_delete_tester_account_internal(v_uid);
    v_count := v_count + 1;
  end loop;
  return v_count;
end;
$$;

revoke all on function public.uchat_purge_expired_tester_accounts() from public, anon, authenticated;

-- Update admin delete tester RPC to use thorough cleanup helper
create or replace function public.uchat_admin_delete_tester_account(p_target_user_id text)
returns void
language plpgsql
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can delete tester IDs.';
  end if;
  perform public.uchat_delete_tester_account_internal(p_target_user_id);
end;
$$;

grant execute on function public.uchat_admin_delete_tester_account(text) to anon, authenticated;

-- 4. Upgrade uchat_validate_session to immediately auto-delete expired tester accounts and log them out
create or replace function public.uchat_validate_session()
returns text
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_tester record;
begin
  if v_uid is null then
    return null;
  end if;

  select user_id, is_revoked, expires_at into v_tester
  from public.tester_accounts
  where user_id = v_uid
  limit 1;

  if v_tester is not null then
    if v_tester.expires_at <= now() then
      perform public.uchat_delete_tester_account_internal(v_uid);
      return null;
    end if;
    if v_tester.is_revoked then
      delete from public.user_sessions where user_id = v_uid;
      return null;
    end if;
  end if;

  return v_uid;
end;
$$;

grant execute on function public.uchat_validate_session() to anon, authenticated;

-- 5. Update tester creation, listing, and invite lookup to expose expires_at and auto-purge expired IDs
create or replace function public.uchat_admin_create_tester_account(
  p_username text,
  p_display_name text,
  p_password text,
  p_note text default '',
  p_custom_apk_url text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_display_name text := left(coalesce(nullif(trim(coalesce(p_display_name, '')), ''), v_username), 60);
  v_password text := coalesce(p_password, '');
  v_note text := left(trim(coalesce(p_note, '')), 240);
  v_custom_url text := left(trim(coalesce(p_custom_apk_url, '')), 500);
  v_user_id text;
  v_invite_token text;
  v_now timestamptz := now();
  v_expires_at timestamptz := now() + interval '7 days';
  v_effective_apk text;
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can generate exclusive tester IDs.';
  end if;

  perform public.uchat_purge_expired_tester_accounts();

  if v_username !~ '^[a-z0-9_]{3,24}$' then
    raise exception 'Test username must be 3-24 lowercase letters, numbers, or underscores.';
  end if;
  if length(v_password) < 6 or length(v_password) > 128 then
    raise exception 'Test password must be between 6 and 128 characters.';
  end if;
  if v_custom_url <> '' and v_custom_url !~* '^https?://' then
    raise exception 'Custom APK URL must start with https:// or http://.';
  end if;
  if exists (select 1 from public.user_accounts where username_lower = v_username)
     or exists (select 1 from public.profiles where username_lower = v_username)
     or exists (select 1 from public.tester_accounts where username_lower = v_username) then
    raise exception 'Username @% is already in use. Choose a different test username.', v_username;
  end if;

  v_user_id := 'tst_' || encode(gen_random_bytes(12), 'hex');
  v_invite_token := encode(gen_random_bytes(18), 'hex');

  insert into public.user_accounts (user_id, username_lower, password_hash, created_at)
  values (v_user_id, v_username, crypt(v_password, gen_salt('bf', 10)), v_now);

  insert into public.profiles (
    id, username, username_lower, display_name, display_name_lower,
    about, online, last_seen, created_at, updated_at
  ) values (
    v_user_id, v_username, v_username, v_display_name, lower(v_display_name),
    'UChat Exclusive Early Tester', false, v_now, v_now, v_now
  );

  insert into public.user_settings (user_id, created_at, updated_at)
  values (v_user_id, v_now, v_now)
  on conflict (user_id) do nothing;

  insert into public.tester_accounts (
    user_id, username_lower, display_name, invite_token, note, custom_apk_url,
    created_by, created_at, updated_at, expires_at
  ) values (
    v_user_id, v_username, v_display_name, v_invite_token, v_note, v_custom_url,
    v_admin_uid, v_now, v_now, v_expires_at
  );

  select coalesce(
    nullif(v_custom_url, ''),
    (select download_url from public.app_releases where id = 'tester' limit 1),
    (select download_url from public.app_releases where id = 'latest' limit 1),
    ''
  ) into v_effective_apk;

  return jsonb_build_object(
    'user_id', v_user_id,
    'username', v_username,
    'display_name', v_display_name,
    'invite_token', v_invite_token,
    'note', v_note,
    'custom_apk_url', v_custom_url,
    'effective_apk_url', v_effective_apk,
    'is_device_bound', false,
    'bound_device_name', '',
    'bound_at', null,
    'download_count', 0,
    'last_downloaded_at', null,
    'login_count', 0,
    'last_login_at', null,
    'blocked_attempts', 0,
    'last_blocked_device', '',
    'last_blocked_at', null,
    'is_revoked', false,
    'created_at', v_now,
    'expires_at', v_expires_at
  );
end;
$$;

grant execute on function public.uchat_admin_create_tester_account(text, text, text, text, text) to anon, authenticated;

create or replace function public.uchat_admin_list_tester_accounts()
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_default_apk text;
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can view exclusive tester accounts.';
  end if;

  perform public.uchat_purge_expired_tester_accounts();

  select coalesce(
    (select download_url from public.app_releases where id = 'tester' limit 1),
    (select download_url from public.app_releases where id = 'latest' limit 1),
    ''
  ) into v_default_apk;

  return coalesce(
    (
      select jsonb_agg(
        jsonb_build_object(
          'user_id', t.user_id,
          'username', t.username_lower,
          'display_name', t.display_name,
          'invite_token', t.invite_token,
          'note', t.note,
          'custom_apk_url', t.custom_apk_url,
          'effective_apk_url', coalesce(nullif(t.custom_apk_url, ''), v_default_apk),
          'is_device_bound', (t.bound_device_hash is not null),
          'bound_device_name', t.bound_device_name,
          'bound_at', t.bound_at,
          'download_count', t.download_count,
          'last_downloaded_at', t.last_downloaded_at,
          'login_count', t.login_count,
          'last_login_at', t.last_login_at,
          'blocked_attempts', t.blocked_attempts,
          'last_blocked_device', t.last_blocked_device,
          'last_blocked_at', t.last_blocked_at,
          'is_revoked', t.is_revoked,
          'created_at', t.created_at,
          'expires_at', t.expires_at
        )
        order by t.created_at desc
      )
      from public.tester_accounts t
    ),
    '[]'::jsonb
  );
end;
$$;

grant execute on function public.uchat_admin_list_tester_accounts() to anon, authenticated;

create or replace function public.uchat_get_tester_invite(p_token text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_token text := lower(trim(coalesce(p_token, '')));
  v_row record;
  v_rel record;
  v_apk_url text;
begin
  if v_token !~ '^[a-f0-9]{16,64}$' then
    return null;
  end if;

  perform public.uchat_purge_expired_tester_accounts();

  select * into v_row from public.tester_accounts where invite_token = v_token limit 1;
  if v_row is null then
    return null;
  end if;

  select * into v_rel from public.app_releases where id = 'tester' limit 1;
  if v_rel is null then
    select * into v_rel from public.app_releases where id = 'latest' limit 1;
  end if;

  v_apk_url := coalesce(nullif(v_row.custom_apk_url, ''), v_rel.download_url, '');

  return jsonb_build_object(
    'username', v_row.username_lower,
    'display_name', v_row.display_name,
    'is_claimed', (v_row.bound_device_hash is not null),
    'bound_device_name', case when v_row.bound_device_hash is not null then v_row.bound_device_name else '' end,
    'bound_at', v_row.bound_at,
    'is_revoked', v_row.is_revoked,
    'download_count', v_row.download_count,
    'apk_download_url', case when v_row.is_revoked then '' else v_apk_url end,
    'apk_version', coalesce(v_rel.version_name, 'Exclusive Tester'),
    'apk_file_name', coalesce(v_rel.file_name, 'uchat-exclusive-tester.apk'),
    'apk_size_bytes', coalesce(v_rel.file_size_bytes, 0),
    'created_at', v_row.created_at,
    'expires_at', v_row.expires_at
  );
end;
$$;

grant execute on function public.uchat_get_tester_invite(text) to anon, authenticated;

-- 6. Strict uchat_signin:
--    - Auto-purges expired (>7d) tester accounts before sign-in
--    - Blocks Test IDs from EVER signing in on the main app (p_tester_only = false)
--    - Blocks regular accounts from EVER signing in on the Exclusive Tester APK (p_tester_only = true)
--    - Permanently locks a Test ID to its first device and rejects any other device (main OR tester app)
create or replace function public.uchat_signin(
  p_username text,
  p_password text,
  p_device_id text default '',
  p_device_name text default 'Android Device',
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default '',
  p_tester_only boolean default false
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_password text := coalesce(p_password, '');
  v_account record;
  v_tester record;
  v_display_name text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 120);
  v_dev_hash text := '';
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_req_ip text := public.uchat_extract_request_ip();
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_msg text;
begin
  perform public.uchat_purge_expired_tester_accounts();

  if v_username = '' or v_password = '' then
    raise exception 'Please enter both your @username and password.';
  end if;

  select user_id, username_lower, password_hash into v_account
  from public.user_accounts where username_lower = v_username limit 1;

  if v_account is null or v_account.password_hash <> crypt(v_password, v_account.password_hash) then
    raise exception 'Invalid @username or password.';
  end if;

  select * into v_tester from public.tester_accounts where user_id = v_account.user_id for update;

  -- Block regular accounts on Exclusive Tester APK
  if coalesce(p_tester_only, false) and v_tester is null then
    raise exception 'This Exclusive Tester APK only allows admin-generated Test IDs. Regular accounts cannot sign in here.';
  end if;

  -- Strict Test ID enforcement (applies on BOTH main app and tester APK)
  if v_tester is not null then
    if v_tester.expires_at <= v_now then
      perform public.uchat_delete_tester_account_internal(v_account.user_id);
      return jsonb_build_object(
        'blocked', true,
        'error', 'This test account has expired after 7 days and was automatically deleted.'
      );
    end if;

    if v_tester.is_revoked then
      raise exception 'This exclusive Test ID has been revoked by UChat Admin.';
    end if;

    if v_dev_id <> '' then
      v_dev_hash := encode(digest(convert_to(v_dev_id, 'UTF8'), 'sha256'), 'hex');
    end if;

    -- Block Test IDs from logging in on the main UChat app!
    if not coalesce(p_tester_only, false) then
      if v_tester.bound_device_hash is not null and (v_dev_hash = '' or v_tester.bound_device_hash <> v_dev_hash) then
        update public.tester_accounts
        set blocked_attempts = blocked_attempts + 1,
            last_blocked_device = left(v_dev_name || ' (Main App)', 80),
            last_blocked_at = v_now,
            updated_at = v_now
        where user_id = v_account.user_id;
      end if;

      return jsonb_build_object(
        'blocked', true,
        'error', 'Exclusive Test IDs cannot sign in on the main UChat app. Please use the Exclusive Tester APK on your registered device.'
      );
    end if;

    if v_dev_id = '' then
      raise exception 'Device verification is required to sign in with an exclusive Test ID.';
    end if;

    if v_tester.bound_device_hash is null then
      -- First login: permanently register this physical device with this Test ID
      update public.tester_accounts
      set bound_device_hash = v_dev_hash,
          bound_device_name = v_dev_name,
          bound_at = v_now,
          login_count = login_count + 1,
          last_login_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;
    elsif v_tester.bound_device_hash <> v_dev_hash then
      -- Another phone tried to reuse this Test ID: persist audit & block
      update public.tester_accounts
      set blocked_attempts = blocked_attempts + 1,
          last_blocked_device = v_dev_name,
          last_blocked_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;

      return jsonb_build_object(
        'blocked', true,
        'error', 'This Test ID is already registered to another device and cannot be used on any other phone.'
      );
    else
      -- Same registered phone signing back in with admin credentials: allowed
      update public.tester_accounts
      set login_count = login_count + 1,
          last_login_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;
    end if;
  end if;

  delete from public.user_sessions where user_id = v_account.user_id and expires_at <= v_now;

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, device_name, device_type, platform, last_active_at, expires_at, created_at)
  values (
    v_token_hash,
    v_account.user_id,
    v_dev_name,
    'mobile',
    'Android',
    v_now,
    case when v_tester is not null then least(v_now + interval '7 days', v_tester.expires_at) else v_now + interval '90 days' end,
    v_now
  );

  if v_dev_id <> '' then
    insert into public.user_device_logins (user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at)
    values (v_account.user_id, v_dev_id, v_dev_name, v_ip, v_loc, v_now, v_now)
    on conflict (user_id, device_id) do update
      set device_name = excluded.device_name,
          ip_address = excluded.ip_address,
          location = excluded.location,
          last_seen_at = v_now;
  end if;

  if v_account.user_id <> 'uchat_service_notification' then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;
    perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_account.user_id, v_msg);
  end if;

  select display_name into v_display_name from public.profiles where id = v_account.user_id limit 1;

  return jsonb_build_object(
    'user_id', v_account.user_id,
    'username', v_account.username_lower,
    'display_name', coalesce(v_display_name, v_account.username_lower),
    'session_token', v_token,
    'login_alert_sent', true,
    'is_tester', (v_tester is not null),
    'tester_expires_at', case when v_tester is not null then v_tester.expires_at else null end
  );
end;
$$;

grant execute on function public.uchat_signin(text, text, text, text, text, text, text, text, boolean) to anon, authenticated;

-- 7. Server-side lock: prevent Exclusive Tester accounts from editing profile fields
--    (presence updates like online / last_seen still work normally)
create or replace function public.uchat_lock_tester_profile_edits()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  v_caller text := public.uchat_uid();
begin
  if exists (select 1 from public.tester_accounts where user_id = old.id)
     and (v_caller is null or not public.uchat_is_admin(v_caller)) then
    if new.username is distinct from old.username
       or new.username_lower is distinct from old.username_lower
       or new.display_name is distinct from old.display_name
       or new.display_name_lower is distinct from old.display_name_lower
       or new.about is distinct from old.about
       or new.avatar_url is distinct from old.avatar_url
       or new.birthday is distinct from old.birthday then
      raise exception 'Profile editing (name, username, photo, bio, birthday) is disabled on Exclusive Tester accounts.';
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_lock_tester_profile_edits on public.profiles;
create trigger trg_lock_tester_profile_edits
  before update on public.profiles
  for each row
  execute function public.uchat_lock_tester_profile_edits();

-- 8. Server-side lock: block Exclusive Tester accounts from approving QR Linked Devices
create or replace function public.uchat_prevent_tester_qr_approve()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if new.approved_user_id is not null
     and exists (select 1 from public.tester_accounts where user_id = new.approved_user_id) then
    raise exception 'Linked Devices is disabled on Exclusive Tester accounts.';
  end if;
  return new;
end;
$$;

drop trigger if exists trg_prevent_tester_qr_approve on public.qr_link_requests;
create trigger trg_prevent_tester_qr_approve
  before insert or update on public.qr_link_requests
  for each row
  execute function public.uchat_prevent_tester_qr_approve();

-- 9. Schedule hourly pg_cron auto-deletion of expired (>7d) tester accounts if pg_cron is enabled
do $cron_tester$
begin
  if exists (select 1 from pg_extension where extname = 'pg_cron') then
    perform cron.schedule(
      'uchat_purge_expired_testers_hourly',
      '15 * * * *',
      $$select public.uchat_purge_expired_tester_accounts();$$
    );
  end if;
exception when others then
  null;
end;
$cron_tester$;

notify pgrst, 'reload schema';

-- ============================================================================
-- UChat v10.2: CRITICAL FIX for Exclusive Tester Immediate Device Locking
-- Root Cause Fixed:
--   In PostgreSQL PL/pgSQL, `v_tester IS NOT NULL` on a RECORD evaluates to
--   FALSE whenever ANY column is NULL (like bound_device_hash on first login!),
--   causing the entire tester device-lock block to be skipped!
--   This patch replaces every `v_tester IS NOT NULL` check with `v_is_tester := FOUND`,
--   drops all old uchat_signin overloads, enforces single-session per tester,
--   and verifies device_id on uchat_validate_session too.
-- ============================================================================

-- 1. Drop ALL old uchat_signin overloads so no APK (old or new) can bypass device lock
drop function if exists public.uchat_signin(text, text);
drop function if exists public.uchat_signin(text, text, text, text, text, text, text, text);
drop function if exists public.uchat_signin(text, text, text, text, text, text, text, text, boolean);

create or replace function public.uchat_signin(
  p_username text,
  p_password text,
  p_device_id text default '',
  p_device_name text default 'Android Device',
  p_ip_address text default '',
  p_location text default '',
  p_login_date text default '',
  p_login_time text default '',
  p_tester_only boolean default false
)
returns jsonb
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_username text := lower(trim(regexp_replace(coalesce(p_username, ''), '^@+', '')));
  v_password text := coalesce(p_password, '');
  v_account record;
  v_tester record;
  v_is_tester boolean := false;
  v_bound_hash text := '';
  v_display_name text;
  v_token text;
  v_token_hash text;
  v_now timestamptz := now();
  v_ist timestamp := now() at time zone 'Asia/Kolkata';
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 120);
  v_dev_hash text := '';
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_req_ip text := public.uchat_extract_request_ip();
  v_ip text := left(coalesce(nullif(nullif(trim(coalesce(p_ip_address, '')), ''), 'Unavailable'), nullif(v_req_ip, ''), 'Unavailable'), 64);
  v_loc text := left(coalesce(nullif(trim(coalesce(p_location, '')), ''), 'Unavailable'), 120);
  v_date text := coalesce(nullif(trim(coalesce(p_login_date, '')), ''), to_char(v_ist, 'DD Mon YYYY'));
  v_time text := coalesce(nullif(trim(coalesce(p_login_time, '')), ''), to_char(v_ist, 'HH12:MI AM'));
  v_msg text;
begin
  perform public.uchat_purge_expired_tester_accounts();

  if v_username = '' or v_password = '' then
    raise exception 'Please enter both your @username and password.';
  end if;

  select user_id, username_lower, password_hash into v_account
  from public.user_accounts where username_lower = v_username limit 1;

  if not found or v_account.password_hash <> crypt(v_password, v_account.password_hash) then
    raise exception 'Invalid @username or password.';
  end if;

  select * into v_tester
  from public.tester_accounts
  where user_id = v_account.user_id
  for update;
  v_is_tester := found;

  -- Regular accounts cannot sign in on the Exclusive Tester APK
  if coalesce(p_tester_only, false) and not v_is_tester then
    raise exception 'This Exclusive Tester APK only allows admin-generated Test IDs. Regular accounts cannot sign in here.';
  end if;

  -- Strict Exclusive Tester enforcement (runs on EVERY Test ID login, main OR tester APK)
  if v_is_tester then
    if v_tester.expires_at <= v_now then
      perform public.uchat_delete_tester_account_internal(v_account.user_id);
      return jsonb_build_object(
        'blocked', true,
        'error', 'This test account has expired after 7 days and was automatically deleted.'
      );
    end if;

    if v_tester.is_revoked then
      raise exception 'This exclusive Test ID has been revoked by UChat Admin.';
    end if;

    if v_dev_id <> '' then
      v_dev_hash := encode(digest(convert_to(v_dev_id, 'UTF8'), 'sha256'), 'hex');
    end if;

    v_bound_hash := coalesce(nullif(trim(v_tester.bound_device_hash), ''), '');

    -- Block Test IDs from signing in on the main UChat app
    if not coalesce(p_tester_only, false) then
      if v_bound_hash <> '' and (v_dev_hash = '' or v_bound_hash <> v_dev_hash) then
        update public.tester_accounts
        set blocked_attempts = blocked_attempts + 1,
            last_blocked_device = left(v_dev_name || ' (Main App)', 80),
            last_blocked_at = v_now,
            updated_at = v_now
        where user_id = v_account.user_id;
      end if;

      return jsonb_build_object(
        'blocked', true,
        'error', 'Exclusive Test IDs cannot sign in on the main UChat app. Please use the Exclusive Tester APK on your registered device.'
      );
    end if;

    if v_dev_id = '' then
      raise exception 'Device verification is required to sign in with an exclusive Test ID.';
    end if;

    if v_bound_hash = '' then
      -- FIRST LOGIN: Immediately and permanently lock this Test ID to this physical device
      update public.tester_accounts
      set bound_device_hash = v_dev_hash,
          bound_device_name = v_dev_name,
          bound_at = v_now,
          login_count = login_count + 1,
          last_login_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;
    elsif v_bound_hash <> v_dev_hash then
      -- DIFFERENT DEVICE: Block login and record blocked share attempt
      update public.tester_accounts
      set blocked_attempts = blocked_attempts + 1,
          last_blocked_device = v_dev_name,
          last_blocked_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;

      return jsonb_build_object(
        'blocked', true,
        'error', 'This Test ID is already locked to another device and cannot be used on any other phone.'
      );
    else
      -- SAME REGISTERED DEVICE: Allow re-login with admin credentials
      update public.tester_accounts
      set login_count = login_count + 1,
          last_login_at = v_now,
          updated_at = v_now
      where user_id = v_account.user_id;
    end if;

    -- Guarantee at most ONE active session on the locked device for tester accounts
    delete from public.user_sessions where user_id = v_account.user_id;
  else
    delete from public.user_sessions where user_id = v_account.user_id and expires_at <= v_now;
  end if;

  v_token := encode(gen_random_bytes(32), 'hex');
  v_token_hash := encode(digest(convert_to(v_token, 'UTF8'), 'sha256'), 'hex');
  insert into public.user_sessions (token_hash, user_id, device_name, device_type, platform, last_active_at, expires_at, created_at)
  values (
    v_token_hash,
    v_account.user_id,
    v_dev_name,
    'mobile',
    'Android',
    v_now,
    case when v_is_tester then least(v_now + interval '7 days', v_tester.expires_at) else v_now + interval '90 days' end,
    v_now
  );

  if v_dev_id <> '' then
    insert into public.user_device_logins (user_id, device_id, device_name, ip_address, location, first_seen_at, last_seen_at)
    values (v_account.user_id, v_dev_id, v_dev_name, v_ip, v_loc, v_now, v_now)
    on conflict (user_id, device_id) do update
      set device_name = excluded.device_name,
          ip_address = excluded.ip_address,
          location = excluded.location,
          last_seen_at = v_now;
  end if;

  if v_account.user_id <> 'uchat_service_notification' then
    v_msg := E'New Login Detected – UChat\n\nA new login to your UChat account was detected.\n\n'
      || '📅 Date: ' || v_date || E'\n'
      || '🕒 Time: ' || v_time || E'\n'
      || '🌐 IP Address: ' || v_ip || E'\n'
      || '📱 Device: ' || v_dev_name || E'\n'
      || '📍 Location: ' || v_loc;
    perform public.uchat_deliver_system_or_privileged_dm('uchat_service_notification', v_account.user_id, v_msg);
  end if;

  select display_name into v_display_name from public.profiles where id = v_account.user_id limit 1;

  return jsonb_build_object(
    'user_id', v_account.user_id,
    'username', v_account.username_lower,
    'display_name', coalesce(v_display_name, v_account.username_lower),
    'session_token', v_token,
    'login_alert_sent', true,
    'is_tester', v_is_tester,
    'tester_expires_at', case when v_is_tester then v_tester.expires_at else null end
  );
end;
$$;

grant execute on function public.uchat_signin(text, text, text, text, text, text, text, text, boolean) to anon, authenticated;

-- 2. Fix uchat_validate_session (use FOUND instead of IS NOT NULL + enforce device lock on active sessions)
drop function if exists public.uchat_validate_session();
drop function if exists public.uchat_validate_session(text, text);
create or replace function public.uchat_validate_session(
  p_device_id text default '',
  p_device_name text default 'Android Device'
)
returns text
language plpgsql
security definer
set search_path = public, extensions
as $$
declare
  v_uid text := public.uchat_uid();
  v_tester record;
  v_is_tester boolean := false;
  v_dev_id text := left(trim(coalesce(p_device_id, '')), 120);
  v_dev_name text := left(coalesce(nullif(trim(coalesce(p_device_name, '')), ''), 'Android Device'), 80);
  v_dev_hash text := '';
  v_bound_hash text := '';
  v_now timestamptz := now();
begin
  if v_uid is null then
    return null;
  end if;

  select user_id, is_revoked, expires_at, bound_device_hash into v_tester
  from public.tester_accounts
  where user_id = v_uid
  for update;
  v_is_tester := found;

  if v_is_tester then
    if v_tester.expires_at <= v_now then
      perform public.uchat_delete_tester_account_internal(v_uid);
      return null;
    end if;
    if v_tester.is_revoked then
      delete from public.user_sessions where user_id = v_uid;
      return null;
    end if;

    if v_dev_id <> '' then
      v_dev_hash := encode(digest(convert_to(v_dev_id, 'UTF8'), 'sha256'), 'hex');
      v_bound_hash := coalesce(nullif(trim(v_tester.bound_device_hash), ''), '');
      if v_bound_hash = '' then
        -- Self-heal any legacy active tester session by immediately locking it to this device
        update public.tester_accounts
        set bound_device_hash = v_dev_hash,
            bound_device_name = v_dev_name,
            bound_at = v_now,
            updated_at = v_now
        where user_id = v_uid;
      elsif v_bound_hash <> v_dev_hash then
        -- Reject any unauthorized device holding a copied/old session
        delete from public.user_sessions where user_id = v_uid;
        return null;
      end if;
    end if;
  end if;

  return v_uid;
end;
$$;

grant execute on function public.uchat_validate_session(text, text) to anon, authenticated;

-- 3. Fix uchat_get_tester_invite (use NOT FOUND instead of record IS NULL)
create or replace function public.uchat_get_tester_invite(p_token text)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_token text := lower(trim(coalesce(p_token, '')));
  v_row record;
  v_rel record;
  v_has_rel boolean := false;
  v_apk_url text;
begin
  if v_token !~ '^[a-f0-9]{16,64}$' then
    return null;
  end if;

  perform public.uchat_purge_expired_tester_accounts();

  select * into v_row from public.tester_accounts where invite_token = v_token limit 1;
  if not found then
    return null;
  end if;

  select * into v_rel from public.app_releases where id = 'tester' limit 1;
  v_has_rel := found;
  if not v_has_rel then
    select * into v_rel from public.app_releases where id = 'latest' limit 1;
    v_has_rel := found;
  end if;

  v_apk_url := coalesce(nullif(v_row.custom_apk_url, ''), case when v_has_rel then v_rel.download_url else null end, '');

  return jsonb_build_object(
    'username', v_row.username_lower,
    'display_name', v_row.display_name,
    'is_claimed', (coalesce(nullif(trim(v_row.bound_device_hash), ''), '') <> ''),
    'bound_device_name', case when coalesce(nullif(trim(v_row.bound_device_hash), ''), '') <> '' then v_row.bound_device_name else '' end,
    'bound_at', v_row.bound_at,
    'is_revoked', v_row.is_revoked,
    'download_count', v_row.download_count,
    'apk_download_url', case when v_row.is_revoked then '' else v_apk_url end,
    'apk_version', coalesce(case when v_has_rel then v_rel.version_name else null end, 'Exclusive Tester'),
    'apk_file_name', coalesce(case when v_has_rel then v_rel.file_name else null end, 'uchat-exclusive-tester.apk'),
    'apk_size_bytes', coalesce(case when v_has_rel then v_rel.file_size_bytes else null end, 0),
    'created_at', v_row.created_at,
    'expires_at', v_row.expires_at
  );
end;
$$;

grant execute on function public.uchat_get_tester_invite(text) to anon, authenticated;

-- 4. Also fix is_device_bound check in uchat_admin_list_tester_accounts for empty strings
create or replace function public.uchat_admin_list_tester_accounts()
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_admin_uid text := public.uchat_uid();
  v_default_apk text;
begin
  if v_admin_uid is null or not public.uchat_is_admin(v_admin_uid) then
    raise exception 'Only UChat admins can view exclusive tester accounts.';
  end if;

  perform public.uchat_purge_expired_tester_accounts();

  select coalesce(
    (select download_url from public.app_releases where id = 'tester' limit 1),
    (select download_url from public.app_releases where id = 'latest' limit 1),
    ''
  ) into v_default_apk;

  return coalesce(
    (
      select jsonb_agg(
        jsonb_build_object(
          'user_id', t.user_id,
          'username', t.username_lower,
          'display_name', t.display_name,
          'invite_token', t.invite_token,
          'note', t.note,
          'custom_apk_url', t.custom_apk_url,
          'effective_apk_url', coalesce(nullif(t.custom_apk_url, ''), v_default_apk),
          'is_device_bound', (coalesce(nullif(trim(t.bound_device_hash), ''), '') <> ''),
          'bound_device_name', t.bound_device_name,
          'bound_at', t.bound_at,
          'download_count', t.download_count,
          'last_downloaded_at', t.last_downloaded_at,
          'login_count', t.login_count,
          'last_login_at', t.last_login_at,
          'blocked_attempts', t.blocked_attempts,
          'last_blocked_device', t.last_blocked_device,
          'last_blocked_at', t.last_blocked_at,
          'is_revoked', t.is_revoked,
          'created_at', t.created_at,
          'expires_at', t.expires_at
        )
        order by t.created_at desc
      )
      from public.tester_accounts t
    ),
    '[]'::jsonb
  );
end;
$$;

grant execute on function public.uchat_admin_list_tester_accounts() to anon, authenticated;

-- Clear any stale pre-fix tester sessions so testers re-verify & bind immediately on next launch
delete from public.user_sessions
where user_id in (select user_id from public.tester_accounts where coalesce(nullif(trim(bound_device_hash), ''), '') = '');

-- =============================================================================
-- UCHAT v10.3: SUPABASE EGRESS REDUCTION (AUTO-SCRUB FINISHED CALL SDP BLOBS)
-- Automatically clears large 20KB-40KB WebRTC sdp_offer / sdp_answer payloads
-- once a call ends (while preserving '__UCHAT_CALL_BUSY__' for busy detection),
-- and purges stale call_ice_candidates older than 1 hour.
-- =============================================================================

update public.calls
set
  sdp_offer = null,
  sdp_answer = case
    when sdp_answer = '__UCHAT_CALL_BUSY__' then sdp_answer
    else null
  end
where status not in ('ringing', 'connecting', 'connected')
  and (
    sdp_offer is not null
    or (sdp_answer is not null and sdp_answer <> '__UCHAT_CALL_BUSY__')
  );

delete from public.call_ice_candidates
where created_at < now() - interval '1 hour';

create or replace function public.uchat_scrub_finished_call_sdp()
returns trigger
language plpgsql
as $$
begin
  if new.status not in ('ringing', 'connecting', 'connected') then
    new.sdp_offer := null;
    if new.sdp_answer is distinct from '__UCHAT_CALL_BUSY__' then
      new.sdp_answer := null;
    end if;
  end if;
  return new;
end;
$$;

drop trigger if exists trg_scrub_finished_call_sdp on public.calls;
create trigger trg_scrub_finished_call_sdp
before insert or update on public.calls
for each row
execute function public.uchat_scrub_finished_call_sdp();

-- =============================================================================
-- UCHAT: GLOBAL DYNAMIC DEFAULT APP LOGO (SPECIAL OCCASIONS / ADMIN BRANDING)
-- Admin can upload a custom default app logo that syncs live across all devices,
-- or delete it to immediately revert every device to the built-in original logo.
-- =============================================================================

create table if not exists public.app_branding (
  id text primary key default 'default',
  logo_url text,
  occasion_label text not null default '',
  updated_by text not null default '',
  updated_at timestamptz not null default now()
);

insert into public.app_branding (id, logo_url, occasion_label, updated_by)
values ('default', null, '', '')
on conflict (id) do nothing;

alter table public.app_branding enable row level security;
alter table public.app_branding replica identity full;

drop policy if exists "app_branding_select_all" on public.app_branding;
create policy "app_branding_select_all"
  on public.app_branding
  for select
  using (true);

grant select on public.app_branding to anon, authenticated;

do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    alter publication supabase_realtime add table public.app_branding;
  end if;
exception when duplicate_object then
  null;
end $$;

create or replace function public.uchat_get_app_branding()
returns jsonb
language plpgsql
stable
security definer
set search_path = public
as $$
declare
  v_row record;
begin
  select * into v_row
  from public.app_branding
  where id = 'default'
  limit 1;

  if not found then
    return jsonb_build_object(
      'id', 'default',
      'logo_url', null,
      'occasion_label', '',
      'updated_at', null
    );
  end if;

  return jsonb_build_object(
    'id', v_row.id,
    'logo_url', v_row.logo_url,
    'occasion_label', coalesce(v_row.occasion_label, ''),
    'updated_at', v_row.updated_at
  );
end;
$$;

grant execute on function public.uchat_get_app_branding() to anon, authenticated;

create or replace function public.uchat_admin_set_app_logo(
  p_logo_url text,
  p_occasion_label text default ''
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid text := public.uchat_uid();
  v_url text := trim(coalesce(p_logo_url, ''));
  v_label text := left(trim(coalesce(p_occasion_label, '')), 60);
  v_prev_url text;
  v_now timestamptz := now();
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can update the default app logo.';
  end if;

  if v_url = '' or (v_url !~* '^https?://' and v_url !~* '^data:image/') then
    raise exception 'A valid image URL is required for the app logo.';
  end if;

  select logo_url into v_prev_url
  from public.app_branding
  where id = 'default'
  limit 1;

  insert into public.app_branding (id, logo_url, occasion_label, updated_by, updated_at)
  values ('default', v_url, v_label, v_uid, v_now)
  on conflict (id) do update
    set logo_url = excluded.logo_url,
        occasion_label = excluded.occasion_label,
        updated_by = excluded.updated_by,
        updated_at = excluded.updated_at;

  return jsonb_build_object(
    'id', 'default',
    'logo_url', v_url,
    'previous_logo_url', v_prev_url,
    'occasion_label', v_label,
    'updated_at', v_now
  );
end;
$$;

grant execute on function public.uchat_admin_set_app_logo(text, text) to anon, authenticated;

create or replace function public.uchat_admin_delete_app_logo()
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid text := public.uchat_uid();
  v_prev_url text;
  v_now timestamptz := now();
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can delete the custom default app logo.';
  end if;

  select logo_url into v_prev_url
  from public.app_branding
  where id = 'default'
  limit 1;

  insert into public.app_branding (id, logo_url, occasion_label, updated_by, updated_at)
  values ('default', null, '', v_uid, v_now)
  on conflict (id) do update
    set logo_url = null,
        occasion_label = '',
        updated_by = excluded.updated_by,
        updated_at = excluded.updated_at;

  return jsonb_build_object(
    'id', 'default',
    'logo_url', null,
    'previous_logo_url', v_prev_url,
    'occasion_label', '',
    'updated_at', v_now
  );
end;
$$;

grant execute on function public.uchat_admin_delete_app_logo() to anon, authenticated;

-- ============================================================================
-- SEASONAL UI GLOBAL CONTROLS (Christmas Home Header Animation Toggle)
-- ============================================================================

create table if not exists public.app_seasonal_ui (
  id text primary key default 'default',
  christmas_header_enabled boolean not null default true,
  updated_by text,
  updated_at timestamptz not null default now()
);

alter table public.app_seasonal_ui enable row level security;

drop policy if exists "app_seasonal_ui_select_all" on public.app_seasonal_ui;
create policy "app_seasonal_ui_select_all"
  on public.app_seasonal_ui
  for select
  to anon, authenticated
  using (true);

insert into public.app_seasonal_ui (id, christmas_header_enabled, updated_at)
values ('default', true, now())
on conflict (id) do nothing;

grant select on public.app_seasonal_ui to anon, authenticated;

alter table public.app_seasonal_ui replica identity full;

do $seasonal_rt$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    if not exists (
      select 1 from pg_publication_tables
      where pubname = 'supabase_realtime'
        and schemaname = 'public'
        and tablename = 'app_seasonal_ui'
    ) then
      execute 'alter publication supabase_realtime add table public.app_seasonal_ui';
    end if;
  end if;
end $seasonal_rt$;

create or replace function public.uchat_get_seasonal_ui()
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_row public.app_seasonal_ui%rowtype;
begin
  select * into v_row
  from public.app_seasonal_ui
  where id = 'default'
  limit 1;

  if not found then
    return jsonb_build_object(
      'id', 'default',
      'christmas_header_enabled', true,
      'updated_at', null
    );
  end if;

  return jsonb_build_object(
    'id', v_row.id,
    'christmas_header_enabled', coalesce(v_row.christmas_header_enabled, true),
    'updated_at', v_row.updated_at
  );
end;
$$;

grant execute on function public.uchat_get_seasonal_ui() to anon, authenticated;

create or replace function public.uchat_admin_set_christmas_banner(
  p_enabled boolean
)
returns jsonb
language plpgsql
security definer
set search_path = public
as $$
declare
  v_uid text := public.uchat_uid();
  v_now timestamptz := now();
  v_val boolean := coalesce(p_enabled, false);
begin
  if v_uid is null or not public.uchat_is_admin(v_uid) then
    raise exception 'Only UChat admins can update the Christmas header animation.';
  end if;

  insert into public.app_seasonal_ui (id, christmas_header_enabled, updated_by, updated_at)
  values ('default', v_val, v_uid, v_now)
  on conflict (id) do update
    set christmas_header_enabled = excluded.christmas_header_enabled,
        updated_by = excluded.updated_by,
        updated_at = excluded.updated_at;

  return jsonb_build_object(
    'id', 'default',
    'christmas_header_enabled', v_val,
    'updated_at', v_now
  );
end;
$$;

grant execute on function public.uchat_admin_set_christmas_banner(boolean) to anon, authenticated;

-- ============================================================================
-- BREVO EMAIL OTP SIGNUP VERIFICATION (non-destructive schema)
-- ============================================================================
create extension if not exists pgcrypto;

alter table public.user_accounts
  add column if not exists email_lower text;
alter table public.user_accounts
  add column if not exists email_verified boolean not null default false;
alter table public.user_accounts
  add column if not exists email_verified_at timestamptz;

create unique index if not exists idx_user_accounts_email_lower_unique
  on public.user_accounts (email_lower)
  where email_lower is not null and email_lower <> '';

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

-- ============================================================================
-- TEMP / DISPOSABLE EMAIL BLOCKING + ADMIN MEMBER EMAIL VISIBILITY
-- ============================================================================
create table if not exists public.blocked_email_domains (
  domain text primary key,
  reason text not null default 'disposable',
  created_at timestamptz not null default now()
);

alter table public.blocked_email_domains enable row level security;
revoke all on public.blocked_email_domains from anon, authenticated;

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

-- ============================================================================
-- UChat Stories (Admin & Affiliates upload; All authenticated users view)
-- ============================================================================
create table if not exists public.stories (
  id uuid primary key default gen_random_uuid(),
  author_id text not null,
  media_url text not null,
  media_type text not null default 'image' check (media_type in ('image', 'video')),
  caption text not null default '',
  overlays_json jsonb not null default '[]'::jsonb,
  created_at timestamptz not null default now(),
  expires_at timestamptz not null default (now() + interval '24 hours')
);

create index if not exists idx_stories_expires_created
  on public.stories (expires_at desc, created_at asc);

create index if not exists idx_stories_author
  on public.stories (author_id, created_at desc);

alter table public.stories enable row level security;

create or replace function public.uchat_can_post_story(p_uid text default public.uchat_uid())
returns boolean
language sql
stable
security definer
set search_path = public
as $fn$
  select exists (
    select 1
    from public.profiles p
    where p.id = p_uid
      and (
        p.is_admin = true
        or p.username_lower = 'uchat'
        or coalesce(p.is_affiliate, false) = true
      )
  );
$fn$;

grant execute on function public.uchat_can_post_story(text) to anon, authenticated;

drop policy if exists "stories_select_active" on public.stories;
create policy "stories_select_active" on public.stories
  for select to anon, authenticated
  using (public.uchat_uid() is not null and expires_at > now());

drop policy if exists "stories_insert_privileged" on public.stories;
create policy "stories_insert_privileged" on public.stories
  for insert to anon, authenticated
  with check (
    public.uchat_uid() = author_id
    and public.uchat_can_post_story(public.uchat_uid())
  );

drop policy if exists "stories_delete_owner_or_admin" on public.stories;
create policy "stories_delete_owner_or_admin" on public.stories
  for delete to anon, authenticated
  using (
    public.uchat_uid() = author_id
    or public.uchat_is_admin(public.uchat_uid())
  );

notify pgrst, 'reload schema';


