/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

alter table public.profiles
    add column if not exists avatar_shape text not null default 'circle';

do $$
begin
    if not exists (
        select 1 from pg_constraint
        where conname = 'profiles_avatar_shape_format_check'
          and conrelid = 'public.profiles'::regclass
    ) then
        alter table public.profiles
            add constraint profiles_avatar_shape_format_check
            check (avatar_shape ~ '^[a-z0-9_]{1,24}$');
    end if;
end;
$$;

create or replace function public.social_set_avatar_shape(p_shape text)
returns text
language plpgsql
security definer
set search_path = public, auth
as $$
declare
    v_uid uuid := auth.uid();
    v_shape text := lower(trim(coalesce(p_shape, '')));
begin
    if v_uid is null then raise exception 'auth_required'; end if;
    if v_shape !~ '^[a-z0-9_]{1,24}$' then raise exception 'invalid_avatar_shape'; end if;
    update public.profiles set avatar_shape = v_shape where user_id = v_uid;
    if not found then raise exception 'profile_not_found'; end if;
    return v_shape;
end;
$$;

revoke all on function public.social_set_avatar_shape(text) from public, anon;
grant execute on function public.social_set_avatar_shape(text) to authenticated;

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
        'avatar_shape', p.avatar_shape,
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
    request_status text,
    avatar_shape text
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
            order by r.created_at desc limit 1),
           p.avatar_shape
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
    created_at timestamptz,
    avatar_shape text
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
           r.created_at,
           p.avatar_shape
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
    activity_updated_at timestamptz,
    avatar_shape text
)
language sql
stable
security definer
set search_path = public, auth
as $$
    select p.user_id, p.display_name, coalesce(h.handle, p.username), p.avatar_url,
           h.account_title, f.created_at, coalesce(a.is_playing, false), a.video_id, a.title, a.artist,
           a.artwork_url, a.updated_at, p.avatar_shape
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
