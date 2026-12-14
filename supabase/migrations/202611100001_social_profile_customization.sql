/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

alter table public.friki_auth_handles
    add column if not exists account_title text not null default 'user';

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conname = 'friki_auth_handles_account_title_check'
          and conrelid = 'public.friki_auth_handles'::regclass
    ) then
        alter table public.friki_auth_handles
            add constraint friki_auth_handles_account_title_check
            check (account_title in ('creator', 'owner', 'user'));
    end if;
end;
$$;

create unique index if not exists friki_auth_handles_single_creator_idx
    on public.friki_auth_handles (account_title)
    where account_title = 'creator';

create table if not exists public.friki_auth_settings (
    setting_key text primary key check (setting_key = 'creator'),
    creator_user_id uuid not null
);
alter table public.friki_auth_settings enable row level security;
revoke all on public.friki_auth_settings from anon, authenticated;
grant all on public.friki_auth_settings to service_role;

insert into public.friki_auth_settings (setting_key, creator_user_id)
select 'creator', user_id
from public.friki_auth_handles
order by created_at, user_id
limit 1
on conflict (setting_key) do nothing;

update public.friki_auth_handles h
set account_title = 'creator'
from public.friki_auth_settings s
where s.setting_key = 'creator'
  and h.user_id = s.creator_user_id
  and h.account_title <> 'creator';

create or replace function public.friki_auth_claim_creator(p_user_id uuid)
returns boolean
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_creator_id uuid;
begin
    if p_user_id is null or not exists (
        select 1 from public.friki_auth_handles h where h.user_id = p_user_id
    ) then raise exception 'friki_account_not_found'; end if;

    insert into public.friki_auth_settings (setting_key, creator_user_id)
    values ('creator', p_user_id)
    on conflict (setting_key) do nothing;

    select s.creator_user_id into v_creator_id
    from public.friki_auth_settings s
    where s.setting_key = 'creator';

    if v_creator_id = p_user_id then
        update public.friki_auth_handles set account_title = 'creator' where user_id = p_user_id;
        return true;
    end if;
    return false;
end;
$$;
revoke all on function public.friki_auth_claim_creator(uuid) from public, anon, authenticated;
grant execute on function public.friki_auth_claim_creator(uuid) to service_role;

create table if not exists public.social_profile_details (
    user_id uuid primary key references public.profiles(user_id) on delete cascade,
    bio text not null default '',
    favorite_tracks jsonb not null default '[]'::jsonb,
    top_tracks jsonb not null default '[]'::jsonb,
    updated_at timestamptz not null default now(),
    constraint social_profile_details_bio_length check (char_length(bio) <= 240),
    constraint social_profile_details_favorites_array check (jsonb_typeof(favorite_tracks) = 'array'),
    constraint social_profile_details_top_tracks_array check (jsonb_typeof(top_tracks) = 'array')
);

alter table public.social_profile_details enable row level security;
revoke all on public.social_profile_details from anon, authenticated;
grant all on public.social_profile_details to service_role;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'profile-avatars',
    'profile-avatars',
    true,
    5242880,
    array['image/jpeg', 'image/png', 'image/webp']::text[]
)
on conflict (id) do update
set public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists friki_profile_avatars_public_read on storage.objects;
create policy friki_profile_avatars_public_read
    on storage.objects for select to public
    using (bucket_id = 'profile-avatars');

drop policy if exists friki_profile_avatars_insert_own on storage.objects;
create policy friki_profile_avatars_insert_own
    on storage.objects for insert to authenticated
    with check (
        bucket_id = 'profile-avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists friki_profile_avatars_update_own on storage.objects;
create policy friki_profile_avatars_update_own
    on storage.objects for update to authenticated
    using (
        bucket_id = 'profile-avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    )
    with check (
        bucket_id = 'profile-avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

drop policy if exists friki_profile_avatars_delete_own on storage.objects;
create policy friki_profile_avatars_delete_own
    on storage.objects for delete to authenticated
    using (
        bucket_id = 'profile-avatars'
        and (storage.foldername(name))[1] = auth.uid()::text
    );

create or replace function public.social_normalize_profile_tracks(p_tracks jsonb, p_max_count integer)
returns jsonb
language plpgsql
immutable
set search_path = public
as $$
declare
    v_track jsonb;
    v_result jsonb := '[]'::jsonb;
    v_song_id text;
    v_title text;
    v_artist text;
    v_album text;
    v_artwork_url text;
    v_duration_ms bigint;
    v_play_count integer;
begin
    if jsonb_typeof(coalesce(p_tracks, 'null'::jsonb)) <> 'array' then
        raise exception 'profile_tracks_must_be_array';
    end if;
    if jsonb_array_length(p_tracks) > p_max_count then
        raise exception 'profile_track_limit_exceeded';
    end if;

    for v_track in select value from jsonb_array_elements(p_tracks) loop
        if jsonb_typeof(v_track) <> 'object' then raise exception 'invalid_profile_track'; end if;
        v_song_id := nullif(trim(coalesce(v_track->>'song_id', '')), '');
        v_title := nullif(trim(coalesce(v_track->>'title', '')), '');
        v_artist := nullif(trim(coalesce(v_track->>'artist', '')), '');
        v_album := nullif(trim(coalesce(v_track->>'album', '')), '');
        v_artwork_url := nullif(trim(coalesce(v_track->>'artwork_url', '')), '');
        v_duration_ms := nullif(v_track->>'duration_ms', '')::bigint;
        v_play_count := coalesce(nullif(v_track->>'play_count', '')::integer, 0);

        if v_song_id is null or length(v_song_id) > 200 then raise exception 'invalid_profile_track_id'; end if;
        if v_title is null or length(v_title) > 200 then raise exception 'invalid_profile_track_title'; end if;
        if v_artist is null or length(v_artist) > 200 then raise exception 'invalid_profile_track_artist'; end if;
        if v_album is not null and length(v_album) > 200 then raise exception 'invalid_profile_track_album'; end if;
        if v_artwork_url is not null and length(v_artwork_url) > 2048 then raise exception 'invalid_profile_track_artwork'; end if;
        if v_duration_ms is not null and v_duration_ms < 0 then raise exception 'invalid_profile_track_duration'; end if;
        if v_play_count < 0 then raise exception 'invalid_profile_track_play_count'; end if;

        v_result := v_result || jsonb_build_array(jsonb_build_object(
            'song_id', v_song_id,
            'title', v_title,
            'artist', v_artist,
            'album', v_album,
            'artwork_url', v_artwork_url,
            'duration_ms', v_duration_ms,
            'play_count', v_play_count
        ));
    end loop;
    return v_result;
end;
$$;

revoke all on function public.social_normalize_profile_tracks(jsonb, integer) from public, anon, authenticated;

create or replace function public.social_get_profile(p_user_id uuid)
returns jsonb
language plpgsql
stable
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_target uuid := coalesce(p_user_id, auth.uid());
    v_profile jsonb;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if v_target is null then raise exception 'profile_not_found'; end if;
    if v_target <> v_uid and not exists (
        select 1 from public.friendships f
        where f.user_low = least(v_uid, v_target) and f.user_high = greatest(v_uid, v_target)
    ) then raise exception 'profile_access_denied'; end if;

    select jsonb_build_object(
        'user_id', p.user_id,
        'display_name', p.display_name,
        'username', coalesce(h.handle, p.username),
        'avatar_url', p.avatar_url,
        'share_activity', p.share_activity,
        'account_title', h.account_title,
        'bio', coalesce(d.bio, ''),
        'favorite_tracks', coalesce(d.favorite_tracks, '[]'::jsonb),
        'top_tracks', coalesce(d.top_tracks, '[]'::jsonb)
    )
    into v_profile
    from public.profiles p
    left join public.friki_auth_handles h on h.user_id = p.user_id
    left join public.social_profile_details d on d.user_id = p.user_id
    where p.user_id = v_target;

    if v_profile is null then raise exception 'profile_not_found'; end if;
    return v_profile;
end;
$$;

drop function if exists public.social_search_profiles(text);
create function public.social_search_profiles(p_query text)
returns table (
    user_id uuid,
    display_name text,
    username text,
    avatar_url text,
    account_title text,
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
           h.account_title,
           exists (
               select 1 from public.friendships f
               where f.user_low = least(v_uid, p.user_id) and f.user_high = greatest(v_uid, p.user_id)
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

drop function if exists public.social_list_friend_requests();
create function public.social_list_friend_requests()
returns table (
    request_id uuid,
    other_user_id uuid,
    display_name text,
    username text,
    avatar_url text,
    account_title text,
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
           h.account_title,
           case when r.recipient_id = auth.uid() then 'incoming' else 'outgoing' end,
           r.created_at
    from public.friend_requests r
    join public.profiles p on p.user_id = case when r.recipient_id = auth.uid() then r.sender_id else r.recipient_id end
    left join public.friki_auth_handles h on h.user_id = p.user_id
    where auth.uid() in (r.sender_id, r.recipient_id) and r.status = 'pending'
    order by r.created_at desc;
$$;

drop function if exists public.social_list_friends();
create function public.social_list_friends()
returns table (
    user_id uuid,
    display_name text,
    username text,
    avatar_url text,
    account_title text,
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
           h.account_title, f.created_at, coalesce(a.is_playing, false), a.video_id, a.title, a.artist,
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

revoke all on function public.social_search_profiles(text) from public, anon;
revoke all on function public.social_list_friend_requests() from public, anon;
revoke all on function public.social_list_friends() from public, anon;
grant execute on function public.social_search_profiles(text) to authenticated;
grant execute on function public.social_list_friend_requests() to authenticated;
grant execute on function public.social_list_friends() to authenticated;

create or replace function public.social_set_owner_title(p_user_id uuid, p_make_owner boolean)
returns text
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_creator_id uuid;
    v_title text;
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    select s.creator_user_id into v_creator_id
    from public.friki_auth_settings s where s.setting_key = 'creator';
    if v_uid <> v_creator_id then raise exception 'creator_only'; end if;
    if p_user_id is null or p_user_id = v_creator_id then raise exception 'invalid_owner_target'; end if;

    v_title := case when coalesce(p_make_owner, false) then 'owner' else 'user' end;
    update public.friki_auth_handles
    set account_title = v_title
    where user_id = p_user_id;
    if not found then raise exception 'profile_not_found'; end if;
    return v_title;
end;
$$;

create or replace function public.social_update_profile(p_bio text, p_favorite_tracks jsonb)
returns void
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_bio text := trim(coalesce(p_bio, ''));
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if char_length(v_bio) > 240 then raise exception 'profile_bio_too_long'; end if;
    insert into public.social_profile_details (user_id, bio, favorite_tracks, updated_at)
    values (v_uid, v_bio, public.social_normalize_profile_tracks(p_favorite_tracks, 6), now())
    on conflict (user_id) do update
    set bio = excluded.bio,
        favorite_tracks = excluded.favorite_tracks,
        updated_at = now();
end;
$$;

create or replace function public.social_update_top_tracks(p_top_tracks jsonb)
returns void
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    insert into public.social_profile_details (user_id, top_tracks, updated_at)
    values (v_uid, public.social_normalize_profile_tracks(p_top_tracks, 3), now())
    on conflict (user_id) do update
    set top_tracks = excluded.top_tracks,
        updated_at = now();
end;
$$;

revoke all on function public.social_get_profile(uuid) from public, anon;
revoke all on function public.social_update_profile(text, jsonb) from public, anon;
revoke all on function public.social_update_top_tracks(jsonb) from public, anon;
revoke all on function public.social_set_owner_title(uuid, boolean) from public, anon, authenticated;
grant execute on function public.social_get_profile(uuid) to authenticated;
grant execute on function public.social_update_profile(text, jsonb) to authenticated;
grant execute on function public.social_update_top_tracks(jsonb) to authenticated;
grant execute on function public.social_set_owner_title(uuid, boolean) to authenticated;

