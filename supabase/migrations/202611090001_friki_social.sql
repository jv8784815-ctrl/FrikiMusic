/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

create table if not exists public.friki_auth_handles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    handle text not null unique,
    auth_email text not null unique,
    created_at timestamptz not null default now(),
    constraint friki_auth_handles_handle_format
        check (handle ~ '^[a-z0-9][a-z0-9_]{2,23}$')
);

alter table public.friki_auth_handles enable row level security;
revoke all on public.friki_auth_handles from anon, authenticated;
grant all on public.friki_auth_handles to service_role;

create table if not exists public.friki_auth_rate_limits (
    attempt_key text primary key,
    failure_count integer not null default 0,
    window_started_at timestamptz not null default now(),
    blocked_until timestamptz,
    updated_at timestamptz not null default now()
);
alter table public.friki_auth_rate_limits enable row level security;
revoke all on public.friki_auth_rate_limits from anon, authenticated;
grant all on public.friki_auth_rate_limits to service_role;

create or replace function public.friki_auth_rate_allowed(p_attempt_key text)
returns boolean
language sql
security definer
set search_path = public
as $$
    select not exists (
        select 1 from public.friki_auth_rate_limits r
        where r.attempt_key = p_attempt_key and r.blocked_until > now()
    );
$$;

create or replace function public.friki_auth_record_attempt(p_attempt_key text, p_succeeded boolean)
returns void
language plpgsql
security definer
set search_path = public
as $$
begin
    if p_succeeded then
        delete from public.friki_auth_rate_limits where attempt_key = p_attempt_key;
        return;
    end if;
    insert into public.friki_auth_rate_limits (attempt_key, failure_count, window_started_at, updated_at)
    values (p_attempt_key, 1, now(), now())
    on conflict (attempt_key) do update
    set failure_count = case
            when public.friki_auth_rate_limits.window_started_at < now() - interval '15 minutes' then 1
            else public.friki_auth_rate_limits.failure_count + 1
        end,
        window_started_at = case
            when public.friki_auth_rate_limits.window_started_at < now() - interval '15 minutes' then now()
            else public.friki_auth_rate_limits.window_started_at
        end,
        blocked_until = case
            when public.friki_auth_rate_limits.window_started_at < now() - interval '15 minutes' then null
            when public.friki_auth_rate_limits.failure_count + 1 >= 6 then now() + interval '15 minutes'
            else public.friki_auth_rate_limits.blocked_until
        end,
        updated_at = now();
end;
$$;
revoke all on function public.friki_auth_rate_allowed(text) from public, anon, authenticated;
revoke all on function public.friki_auth_record_attempt(text, boolean) from public, anon, authenticated;
grant execute on function public.friki_auth_rate_allowed(text) to service_role;
grant execute on function public.friki_auth_record_attempt(text, boolean) to service_role;

create table if not exists public.social_conversations (
    id uuid primary key default gen_random_uuid(),
    user_low uuid not null references auth.users(id) on delete cascade,
    user_high uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now(),
    constraint social_conversations_distinct_users check (user_low < user_high),
    constraint social_conversations_unique_pair unique (user_low, user_high)
);

create table if not exists public.social_messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.social_conversations(id) on delete cascade,
    sender_id uuid not null references auth.users(id) on delete cascade,
    body text not null check (char_length(trim(body)) between 1 and 2000),
    created_at timestamptz not null default now(),
    edited_at timestamptz,
    deleted_at timestamptz
);

create index if not exists social_messages_conversation_created_idx
    on public.social_messages (conversation_id, created_at desc);
create index if not exists social_messages_sender_created_idx
    on public.social_messages (sender_id, created_at desc);

alter table public.social_conversations enable row level security;
alter table public.social_messages enable row level security;

drop policy if exists social_conversations_read_member on public.social_conversations;
create policy social_conversations_read_member
    on public.social_conversations for select to authenticated
    using (auth.uid() = user_low or auth.uid() = user_high);

drop policy if exists social_messages_read_member on public.social_messages;
create policy social_messages_read_member
    on public.social_messages for select to authenticated
    using (exists (
        select 1 from public.social_conversations c
        where c.id = conversation_id
          and auth.uid() in (c.user_low, c.user_high)
    ));

drop policy if exists social_messages_send_as_self on public.social_messages;
create policy social_messages_send_as_self
    on public.social_messages for insert to authenticated
    with check (
        sender_id = auth.uid()
        and exists (
            select 1 from public.social_conversations c
            where c.id = conversation_id
              and auth.uid() in (c.user_low, c.user_high)
        )
    );

grant select on public.social_conversations to authenticated;
grant select, insert on public.social_messages to authenticated;
revoke all on public.social_conversations, public.social_messages from anon;

create or replace function public.social_search_profiles(p_query text)
returns table (
    user_id uuid,
    display_name text,
    username text,
    avatar_url text,
    is_friend boolean,
    request_status text
)
language plpgsql
stable
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_query text := trim(coalesce(p_query, ''));
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if char_length(v_query) < 2 then raise exception 'query_too_short'; end if;

    return query
    select p.user_id,
           p.display_name,
           coalesce(h.handle, p.username),
           p.avatar_url,
           exists (
               select 1 from public.friendships f
               where (f.user_low = least(v_uid, p.user_id) and f.user_high = greatest(v_uid, p.user_id))
           ),
           (select r.status from public.friend_requests r
            where r.status = 'pending'
              and ((r.sender_id = v_uid and r.recipient_id = p.user_id)
                or (r.sender_id = p.user_id and r.recipient_id = v_uid))
            order by r.created_at desc limit 1)
    from public.profiles p
    join public.friki_auth_handles h on h.user_id = p.user_id
    where p.user_id <> v_uid
      and (p.display_name ilike v_query || '%' or h.handle ilike v_query || '%')
    order by p.display_name
    limit 30;
end;
$$;

create or replace function public.social_send_friend_request(p_recipient_id uuid)
returns uuid
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_request_id uuid;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if p_recipient_id is null or p_recipient_id = v_uid then raise exception 'invalid_recipient'; end if;
    if not exists (select 1 from public.friki_auth_handles h where h.user_id = p_recipient_id) then
        raise exception 'profile_not_found';
    end if;

    perform pg_advisory_xact_lock(hashtextextended(least(v_uid, p_recipient_id)::text || ':' || greatest(v_uid, p_recipient_id)::text, 0));

    if exists (
        select 1 from public.friendships f
        where f.user_low = least(v_uid, p_recipient_id)
          and f.user_high = greatest(v_uid, p_recipient_id)
    ) then
        raise exception 'already_friends';
    end if;

    select r.id into v_request_id from public.friend_requests r
    where r.sender_id = v_uid and r.recipient_id = p_recipient_id and r.status = 'pending'
    order by r.created_at desc limit 1;
    if v_request_id is not null then return v_request_id; end if;

    select r.id into v_request_id from public.friend_requests r
    where r.sender_id = p_recipient_id and r.recipient_id = v_uid and r.status = 'pending'
    order by r.created_at desc limit 1;
    if v_request_id is not null then
        update public.friend_requests
        set status = 'accepted', responded_at = now()
        where id = v_request_id;
        insert into public.friendships (user_low, user_high, created_at)
        values (least(v_uid, p_recipient_id), greatest(v_uid, p_recipient_id), now())
        on conflict do nothing;
        return v_request_id;
    end if;

    insert into public.friend_requests (sender_id, recipient_id, status, created_at)
    values (v_uid, p_recipient_id, 'pending', now())
    returning id into v_request_id;
    return v_request_id;
end;
$$;

create or replace function public.social_respond_friend_request(p_request_id uuid, p_accept boolean)
returns boolean
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_sender uuid;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    select r.sender_id into v_sender
    from public.friend_requests r
    where r.id = p_request_id and r.recipient_id = v_uid and r.status = 'pending'
    for update;
    if v_sender is null then return false; end if;

    perform pg_advisory_xact_lock(hashtextextended(least(v_uid, v_sender)::text || ':' || greatest(v_uid, v_sender)::text, 0));
    update public.friend_requests
    set status = case when p_accept then 'accepted' else 'rejected' end,
        responded_at = now()
    where id = p_request_id;

    if p_accept then
        insert into public.friendships (user_low, user_high, created_at)
        values (least(v_uid, v_sender), greatest(v_uid, v_sender), now())
        on conflict do nothing;
    end if;
    return true;
end;
$$;

create or replace function public.social_list_friend_requests()
returns table (
    request_id uuid,
    other_user_id uuid,
    display_name text,
    username text,
    avatar_url text,
    direction text,
    created_at timestamptz
)
language sql
stable
security definer
set search_path = public, auth
as $$
    select r.id,
           p.user_id,
           p.display_name,
           coalesce(h.handle, p.username),
           p.avatar_url,
           case when r.recipient_id = auth.uid() then 'incoming' else 'outgoing' end,
           r.created_at
    from public.friend_requests r
    join public.profiles p on p.user_id = case when r.recipient_id = auth.uid() then r.sender_id else r.recipient_id end
    left join public.friki_auth_handles h on h.user_id = p.user_id
    where auth.uid() in (r.sender_id, r.recipient_id) and r.status = 'pending'
    order by r.created_at desc;
$$;

create or replace function public.social_list_friends()
returns table (
    user_id uuid,
    display_name text,
    username text,
    avatar_url text,
    friends_since timestamptz,
    is_playing boolean,
    video_id text,
    title text,
    artist text,
    artwork_url text,
    activity_updated_at timestamptz
)
language sql
stable
security definer
set search_path = public, auth
as $$
    select p.user_id, p.display_name, coalesce(h.handle, p.username), p.avatar_url,
           f.created_at, coalesce(a.is_playing, false), a.video_id, a.title, a.artist,
           a.artwork_url, a.updated_at
    from public.friendships f
    join public.profiles p on p.user_id = case when f.user_low = auth.uid() then f.user_high else f.user_low end
    left join public.friki_auth_handles h on h.user_id = p.user_id
    left join public.friend_activity a on a.user_id = p.user_id
        and a.updated_at > now() - interval '15 minutes'
        and p.share_activity
    where auth.uid() in (f.user_low, f.user_high)
    order by f.created_at desc;
$$;

create or replace function public.social_remove_friend(p_other_user_id uuid)
returns boolean
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    delete from public.friendships f
    where f.user_low = least(v_uid, p_other_user_id)
      and f.user_high = greatest(v_uid, p_other_user_id);
    delete from public.friend_requests r
    where (r.sender_id = v_uid and r.recipient_id = p_other_user_id)
       or (r.sender_id = p_other_user_id and r.recipient_id = v_uid);
    return true;
end;
$$;

create or replace function public.social_set_activity(
    p_video_id text,
    p_title text,
    p_artist text,
    p_artwork_url text,
    p_duration_ms bigint,
    p_position_ms bigint,
    p_is_playing boolean
)
returns void
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    perform pg_advisory_xact_lock(hashtextextended(v_uid::text, 0));
    delete from public.friend_activity where user_id = v_uid;
    if nullif(trim(coalesce(p_video_id, '')), '') is null then return; end if;
    insert into public.friend_activity (
        user_id, video_id, title, artist, artwork_url, duration_ms,
        position_ms, is_playing, updated_at
    ) values (
        v_uid, p_video_id, coalesce(p_title, ''), coalesce(p_artist, ''), p_artwork_url,
        greatest(coalesce(p_duration_ms, 0), 0), greatest(coalesce(p_position_ms, 0), 0),
        coalesce(p_is_playing, false), now()
    );
end;
$$;

create or replace function public.social_set_activity_privacy(p_share_activity boolean)
returns void
language plpgsql
security definer
set search_path = public, auth
as $$
begin
    if auth.uid() is null then raise exception 'auth_required'; end if;
    update public.profiles
    set share_activity = coalesce(p_share_activity, false), updated_at = now()
    where user_id = auth.uid();
end;
$$;

create or replace function public.social_create_or_get_conversation(p_other_user_id uuid)
returns uuid
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_low uuid;
    v_high uuid;
    v_id uuid;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if p_other_user_id is null or p_other_user_id = v_uid then raise exception 'invalid_recipient'; end if;
    v_low := least(v_uid, p_other_user_id);
    v_high := greatest(v_uid, p_other_user_id);
    if not exists (select 1 from public.friendships f where f.user_low = v_low and f.user_high = v_high) then
        raise exception 'friendship_required';
    end if;
    insert into public.social_conversations (user_low, user_high)
    values (v_low, v_high)
    on conflict (user_low, user_high) do nothing;
    select c.id into v_id from public.social_conversations c
    where c.user_low = v_low and c.user_high = v_high;
    return v_id;
end;
$$;

create or replace function public.social_share_playlist(
    p_name text,
    p_description text,
    p_artwork_url text,
    p_tracks jsonb,
    p_invited_user_ids uuid[] default '{}'
)
returns uuid
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_playlist_id uuid := gen_random_uuid();
    v_track jsonb;
    v_position integer := 0;
    v_invited uuid;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if nullif(trim(coalesce(p_name, '')), '') is null then raise exception 'playlist_name_required'; end if;
    if jsonb_typeof(coalesce(p_tracks, 'null'::jsonb)) <> 'array' then
        raise exception 'playlist_track_count_invalid';
    end if;
    if jsonb_array_length(p_tracks) not between 1 and 500 then
        raise exception 'playlist_track_count_invalid';
    end if;

    insert into public.playlists (
        id, owner_id, name, description, visibility, created_at, updated_at, artwork_url
    ) values (
        v_playlist_id, v_uid, left(trim(p_name), 100), nullif(trim(p_description), ''),
        'friends', now(), now(), nullif(trim(p_artwork_url), '')
    );
    insert into public.playlist_members (playlist_id, user_id, role, invited_by, created_at)
    values (v_playlist_id, v_uid, 'editor', v_uid, now())
    on conflict do nothing;

    foreach v_invited in array coalesce(p_invited_user_ids, '{}'::uuid[]) loop
        if v_invited = v_uid then continue; end if;
        if not exists (
            select 1 from public.friendships f
            where f.user_low = least(v_uid, v_invited)
              and f.user_high = greatest(v_uid, v_invited)
        ) then raise exception 'playlist_invite_requires_friend'; end if;
        insert into public.playlist_members (playlist_id, user_id, role, invited_by, created_at)
        values (v_playlist_id, v_invited, 'editor', v_uid, now())
        on conflict do nothing;
    end loop;

    for v_track in select value from jsonb_array_elements(p_tracks) loop
        v_position := v_position + 1;
        insert into public.playlist_tracks (
            id, playlist_id, position, provider, provider_track_id, title, artist,
            album, artwork_url, duration_ms, added_by, created_at
        ) values (
            gen_random_uuid(), v_playlist_id, v_position,
            coalesce(nullif(v_track->>'provider', ''), 'youtube_music'),
            coalesce(v_track->>'provider_track_id', ''),
            coalesce(v_track->>'title', ''), coalesce(v_track->>'artist', ''),
            nullif(v_track->>'album', ''), nullif(v_track->>'artwork_url', ''),
            nullif(v_track->>'duration_ms', '')::bigint, v_uid, now()
        );
    end loop;
    return v_playlist_id;
end;
$$;

create or replace function public.social_list_playlists()
returns table (
    playlist_id uuid,
    name text,
    description text,
    artwork_url text,
    owner_id uuid,
    owner_name text,
    role text,
    track_count bigint,
    updated_at timestamptz
)
language sql
stable
security definer
set search_path = public, auth
as $$
    select p.id, p.name, p.description, p.artwork_url, p.owner_id,
           owner_profile.display_name,
           case when p.owner_id = auth.uid() then 'owner' else member.role end,
           (select count(*) from public.playlist_tracks t where t.playlist_id = p.id),
           p.updated_at
    from public.playlist_members member
    join public.playlists p on p.id = member.playlist_id
    left join public.profiles owner_profile on owner_profile.user_id = p.owner_id
    where member.user_id = auth.uid()
    order by p.updated_at desc;
$$;

create or replace function public.social_get_playlist_tracks(p_playlist_id uuid)
returns table (
    track_id uuid,
    track_position integer,
    provider text,
    provider_track_id text,
    title text,
    artist text,
    album text,
    artwork_url text,
    duration_ms bigint,
    added_by uuid
)
language plpgsql
stable
security definer
set search_path = public, auth
as $$
begin
    if auth.uid() is null then raise exception 'auth_required'; end if;
    if not exists (
        select 1 from public.playlist_members m
        where m.playlist_id = p_playlist_id and m.user_id = auth.uid()
    ) then raise exception 'playlist_access_denied'; end if;
    return query
    select t.id, t.position, t.provider, t.provider_track_id, t.title, t.artist,
           t.album, t.artwork_url, t.duration_ms, t.added_by
    from public.playlist_tracks t
    where t.playlist_id = p_playlist_id
    order by t.position, t.created_at;
end;
$$;

create or replace function public.social_add_playlist_track(
    p_playlist_id uuid,
    p_provider text,
    p_provider_track_id text,
    p_title text,
    p_artist text,
    p_album text default null,
    p_artwork_url text default null,
    p_duration_ms bigint default null
)
returns uuid
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_track_id uuid := gen_random_uuid();
    v_position integer;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if not exists (
        select 1 from public.playlist_members m
        where m.playlist_id = p_playlist_id and m.user_id = v_uid and m.role = 'editor'
    ) then raise exception 'playlist_edit_denied'; end if;
    select coalesce(max(t.position), 0) + 1 into v_position
    from public.playlist_tracks t where t.playlist_id = p_playlist_id;
    insert into public.playlist_tracks (
        id, playlist_id, position, provider, provider_track_id, title, artist,
        album, artwork_url, duration_ms, added_by, created_at
    ) values (
        v_track_id, p_playlist_id, v_position, p_provider, p_provider_track_id,
        p_title, p_artist, p_album, p_artwork_url, p_duration_ms, v_uid, now()
    );
    update public.playlists set updated_at = now() where id = p_playlist_id;
    return v_track_id;
end;
$$;

create or replace function public.friki_delete_user_data(p_user_id uuid)
returns void
language plpgsql
security definer
set search_path = public, auth
as $$
begin
    if p_user_id is null then raise exception 'user_required'; end if;
    delete from public.social_conversations where user_low = p_user_id or user_high = p_user_id;
    delete from public.friend_activity where user_id = p_user_id;
    delete from public.friend_requests where sender_id = p_user_id or recipient_id = p_user_id;
    delete from public.friendships where user_low = p_user_id or user_high = p_user_id;
    update public.playlist_members set invited_by = null where invited_by = p_user_id;
    delete from public.playlist_tracks where added_by = p_user_id;
    delete from public.playlist_tracks where playlist_id in (
        select p.id from public.playlists p where p.owner_id = p_user_id
    );
    delete from public.playlist_members where user_id = p_user_id or playlist_id in (
        select p.id from public.playlists p where p.owner_id = p_user_id
    );
    delete from public.playlists where owner_id = p_user_id;
    delete from public.profiles where user_id = p_user_id;
    delete from public.friki_auth_handles where user_id = p_user_id;
end;
$$;

revoke all on function public.social_search_profiles(text) from public, anon;
revoke all on function public.social_send_friend_request(uuid) from public, anon;
revoke all on function public.social_respond_friend_request(uuid, boolean) from public, anon;
revoke all on function public.social_list_friend_requests() from public, anon;
revoke all on function public.social_list_friends() from public, anon;
revoke all on function public.social_remove_friend(uuid) from public, anon;
revoke all on function public.social_set_activity(text, text, text, text, bigint, bigint, boolean) from public, anon;
revoke all on function public.social_set_activity_privacy(boolean) from public, anon;
revoke all on function public.social_create_or_get_conversation(uuid) from public, anon;
revoke all on function public.social_share_playlist(text, text, text, jsonb, uuid[]) from public, anon;
revoke all on function public.social_list_playlists() from public, anon;
revoke all on function public.social_get_playlist_tracks(uuid) from public, anon;
revoke all on function public.social_add_playlist_track(uuid, text, text, text, text, text, text, bigint) from public, anon;
revoke all on function public.friki_delete_user_data(uuid) from public, anon, authenticated;

grant execute on function public.social_search_profiles(text) to authenticated;
grant execute on function public.social_send_friend_request(uuid) to authenticated;
grant execute on function public.social_respond_friend_request(uuid, boolean) to authenticated;
grant execute on function public.social_list_friend_requests() to authenticated;
grant execute on function public.social_list_friends() to authenticated;
grant execute on function public.social_remove_friend(uuid) to authenticated;
grant execute on function public.social_set_activity(text, text, text, text, bigint, bigint, boolean) to authenticated;
grant execute on function public.social_set_activity_privacy(boolean) to authenticated;
grant execute on function public.social_create_or_get_conversation(uuid) to authenticated;
grant execute on function public.social_share_playlist(text, text, text, jsonb, uuid[]) to authenticated;
grant execute on function public.social_list_playlists() to authenticated;
grant execute on function public.social_get_playlist_tracks(uuid) to authenticated;
grant execute on function public.social_add_playlist_track(uuid, text, text, text, text, text, text, bigint) to authenticated;
grant execute on function public.friki_delete_user_data(uuid) to service_role;

do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
       and not exists (
           select 1 from pg_publication_tables
           where pubname = 'supabase_realtime'
             and schemaname = 'public'
             and tablename = 'social_messages'
       ) then
        alter publication supabase_realtime add table public.social_messages;
    end if;
end;
$$;
