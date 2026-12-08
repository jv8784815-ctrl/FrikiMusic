-- Friki Auth's server-side Edge Function manages profile rows with service_role.
-- The existing profiles table may have had its default table grants restricted.
grant select, insert, update, delete on table public.profiles to service_role;
