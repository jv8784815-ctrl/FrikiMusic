/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

const json = (body: unknown, status = 200, extraHeaders: Record<string, string> = {}) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, ...extraHeaders, "Content-Type": "application/json; charset=utf-8" },
  });

const requiredEnv = (name: string) => {
  const value = Deno.env.get(name);
  if (!value) throw new Error(`Missing server configuration: ${name}`);
  return value;
};

function configuredKey(name: string, legacyName: string): string {
  const dictionary = Deno.env.get(name);
  if (dictionary) {
    const parsed = JSON.parse(dictionary) as Record<string, string>;
    if (parsed.default) return parsed.default;
    const first = Object.values(parsed)[0];
    if (first) return first;
  }
  return requiredEnv(legacyName);
}

const supabaseUrl = requiredEnv("SUPABASE_URL");
const secretKey = configuredKey("SUPABASE_SECRET_KEYS", "SUPABASE_SERVICE_ROLE_KEY");
const publishableKey = configuredKey("SUPABASE_PUBLISHABLE_KEYS", "SUPABASE_ANON_KEY");

const admin = createClient(supabaseUrl, secretKey, {
  auth: { autoRefreshToken: false, persistSession: false },
});

const authClient = (): SupabaseClient => createClient(supabaseUrl, publishableKey, {
  auth: { autoRefreshToken: false, persistSession: false },
});

function normalizeHandle(value: string): string {
  return value.normalize("NFKD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9_]+/g, "_")
    .replace(/_+/g, "_")
    .replace(/^_+|_+$/g, "")
    .slice(0, 24);
}

function validateDisplayName(value: unknown): string {
  if (typeof value !== "string") throw new Error("Ingresa un nombre para tu perfil.");
  const name = value.trim().replace(/\s+/g, " ");
  if (name.length < 2 || name.length > 40) throw new Error("El nombre debe tener entre 2 y 40 caracteres.");
  return name;
}

function validatePassword(value: unknown): string {
  if (typeof value !== "string" || value.length < 10 || value.length > 128) {
    throw new Error("La contraseña debe tener entre 10 y 128 caracteres.");
  }
  return value;
}

function internalEmail(userId: string): string {
  return `u-${userId}@accounts.frikimusic.invalid`;
}

async function attemptKey(handle: string, request: Request): Promise<string> {
  const forwarded = request.headers.get("cf-connecting-ip")
    ?? request.headers.get("x-forwarded-for")?.split(",")[0]?.trim()
    ?? "unknown";
  const input = new TextEncoder().encode(`${handle}:${forwarded}`);
  const digest = await crypto.subtle.digest("SHA-256", input);
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}

async function loginAllowed(key: string): Promise<boolean> {
  const { data, error } = await admin.rpc("friki_auth_rate_allowed", { p_attempt_key: key });
  if (error) throw new Error("No se pudo validar el acceso. Inténtalo de nuevo.");
  return data === true;
}

async function recordLogin(key: string, succeeded: boolean): Promise<void> {
  await admin.rpc("friki_auth_record_attempt", { p_attempt_key: key, p_succeeded: succeeded });
}

async function getUserFromRequest(request: Request) {
  const authorization = request.headers.get("authorization") ?? "";
  const token = authorization.match(/^Bearer\s+(.+)$/i)?.[1];
  if (!token) throw new Error("Inicia sesión para continuar.");
  const { data, error } = await authClient().auth.getUser(token);
  if (error || !data.user) throw new Error("La sesión venció. Inicia sesión otra vez.");
  return { user: data.user, token };
}

async function authEmailForUser(userId: string): Promise<string> {
  const { data, error } = await admin
    .from("friki_auth_handles")
    .select("auth_email")
    .eq("user_id", userId)
    .maybeSingle();
  if (error || !data?.auth_email) throw new Error("No se encontró la cuenta Friki Auth.");
  return data.auth_email as string;
}

async function verifyPassword(email: string, password: string): Promise<void> {
  const { error } = await authClient().auth.signInWithPassword({ email, password });
  if (error) throw new Error("La contraseña actual no es correcta.");
}

async function safeSession(email: string, password: string) {
  const { data, error } = await authClient().auth.signInWithPassword({ email, password });
  if (error || !data.session || !data.user) {
    throw new Error("Nombre o contraseña incorrectos.");
  }
  const { data: profile, error: profileError } = await admin
    .from("profiles")
    .select("user_id, display_name, username, avatar_url, share_activity")
    .eq("user_id", data.user.id)
    .maybeSingle();
  if (profileError || !profile) throw new Error("No se pudo cargar el perfil Friki Auth.");
  const { data: profileDetails, error: detailsError } = await admin
    .from("social_profile_details")
    .select("bio, favorite_tracks, top_tracks")
    .eq("user_id", data.user.id)
    .maybeSingle();
  if (detailsError) throw new Error("No se pudieron cargar los detalles del perfil.");
  const { data: account, error: accountError } = await admin
    .from("friki_auth_handles")
    .select("handle, account_title")
    .eq("user_id", data.user.id)
    .maybeSingle();
  if (accountError || !account) throw new Error("No se pudo cargar el título de la cuenta.");
  return {
    session: {
      access_token: data.session.access_token,
      refresh_token: data.session.refresh_token,
      expires_in: data.session.expires_in,
      expires_at: data.session.expires_at,
      token_type: data.session.token_type,
      user_id: data.user.id,
    },
    profile: {
      ...profile,
      username: account.handle,
      bio: profileDetails?.bio ?? "",
      favorite_tracks: profileDetails?.favorite_tracks ?? [],
      top_tracks: profileDetails?.top_tracks ?? [],
      account_title: account.account_title,
    },
  };
}

async function register(displayName: string, password: string) {
  const handle = normalizeHandle(displayName);
  if (handle.length < 3) throw new Error("El nombre debe producir un usuario de al menos 3 caracteres.");

  const { data: existing, error: lookupError } = await admin
    .from("friki_auth_handles")
    .select("user_id")
    .eq("handle", handle)
    .maybeSingle();
  if (lookupError) throw new Error("No se pudo comprobar el nombre. Inténtalo de nuevo.");
  if (existing) throw new Error("Ese nombre ya tiene una cuenta social. Inicia sesión con tu contraseña.");

  const userId = crypto.randomUUID();
  const email = internalEmail(userId);
  const { data: created, error: createError } = await admin.auth.admin.createUser({
    email,
    password,
    email_confirm: true,
    user_metadata: { display_name: displayName, friki_handle: handle },
  });
  if (createError || !created.user) {
    throw new Error("No se pudo crear la cuenta Friki Auth. Inténtalo de nuevo.");
  }

  const user = created.user;
  const { error: handleError } = await admin.from("friki_auth_handles").insert({
    user_id: user.id,
    handle,
    auth_email: email,
  });
  if (handleError) {
    await admin.auth.admin.deleteUser(user.id);
    if (handleError.code === "23505") throw new Error("Ese nombre ya tiene una cuenta social. Elige otro nombre.");
    throw new Error("No se pudo guardar el identificador Friki Auth.");
  }

  const { error: profileError } = await admin.from("profiles").upsert({
    user_id: user.id,
    username: null,
    display_name: displayName,
    share_activity: false,
    updated_at: new Date().toISOString(),
  }, { onConflict: "user_id" });
  if (profileError) {
    console.error("Friki Auth profile upsert failed", {
      code: profileError.code,
      message: profileError.message,
      details: profileError.details,
      hint: profileError.hint,
    });
    await admin.from("friki_auth_handles").delete().eq("user_id", user.id);
    await admin.auth.admin.deleteUser(user.id);
    throw new Error(`No se pudo crear el perfil social (${profileError.code ?? "error sin código"}).`);
  }

  const { error: creatorError } = await admin.rpc("friki_auth_claim_creator", { p_user_id: user.id });
  if (creatorError) {
    await admin.from("profiles").delete().eq("user_id", user.id);
    await admin.from("friki_auth_handles").delete().eq("user_id", user.id);
    await admin.auth.admin.deleteUser(user.id);
    throw new Error("No se pudo asignar el título inicial de la cuenta.");
  }
  return await safeSession(email, password);
}

async function signIn(displayName: string, password: string, request: Request) {
  const handle = normalizeHandle(displayName);
  const rateKey = await attemptKey(handle, request);
  if (!await loginAllowed(rateKey)) {
    return json({ error: "Demasiados intentos. Espera 15 minutos y vuelve a probar." }, 429, { "Retry-After": "900" });
  }

  const { data, error } = await admin
    .from("friki_auth_handles")
    .select("auth_email")
    .eq("handle", handle)
    .maybeSingle();
  if (error || !data?.auth_email) {
    await recordLogin(rateKey, false);
    throw new Error("Nombre o contraseña incorrectos.");
  }

  try {
    const session = await safeSession(data.auth_email as string, password);
    await recordLogin(rateKey, true);
    return json(session);
  } catch {
    await recordLogin(rateKey, false);
    throw new Error("Nombre o contraseña incorrectos.");
  }
}

async function changePassword(request: Request, currentPassword: string, newPassword: string) {
  const { user } = await getUserFromRequest(request);
  const email = await authEmailForUser(user.id);
  await verifyPassword(email, currentPassword);
  const { error } = await admin.auth.admin.updateUserById(user.id, { password: newPassword });
  if (error) throw new Error("No se pudo cambiar la contraseña.");
  return json({ ok: true });
}

async function updateName(request: Request, displayName: string) {
  const { user } = await getUserFromRequest(request);
  const handle = normalizeHandle(displayName);
  if (handle.length < 3) throw new Error("El nombre debe producir un usuario de al menos 3 caracteres.");
  const { error: handleError } = await admin
    .from("friki_auth_handles")
    .update({ handle })
    .eq("user_id", user.id);
  if (handleError?.code === "23505") throw new Error("Ese nombre ya lo usa otra cuenta.");
  if (handleError) throw new Error("No se pudo actualizar el nombre de usuario.");
  const { error: profileError } = await admin
    .from("profiles")
    .update({ display_name: displayName, username: handle, updated_at: new Date().toISOString() })
    .eq("user_id", user.id);
  if (profileError) throw new Error("No se pudo actualizar el nombre del perfil.");
  await admin.auth.admin.updateUserById(user.id, {
    user_metadata: { ...user.user_metadata, display_name: displayName, friki_handle: handle },
  });
  return json({ ok: true, display_name: displayName, username: handle });
}

async function deleteAccount(request: Request, password: string) {
  const { user } = await getUserFromRequest(request);
  const email = await authEmailForUser(user.id);
  await verifyPassword(email, password);
  const { data: profile, error: profileError } = await admin
    .from("profiles")
    .select("avatar_url")
    .eq("user_id", user.id)
    .maybeSingle();
  if (profileError) throw new Error("No se pudo preparar la eliminación de la foto de perfil.");
  const avatarMarker = "/storage/v1/object/public/profile-avatars/";
  const avatarPath = profile?.avatar_url?.startsWith(`${supabaseUrl}${avatarMarker}`)
    ? profile.avatar_url.slice(`${supabaseUrl}${avatarMarker}`.length).split("?")[0]
    : "";
  if (avatarPath === `${user.id}/avatar`) {
    const { error: avatarError } = await admin.storage.from("profile-avatars").remove([avatarPath]);
    if (avatarError) throw new Error("No se pudo borrar la foto de perfil. La cuenta sigue activa.");
  }
  const { error: cleanupError } = await admin.rpc("friki_delete_user_data", { p_user_id: user.id });
  if (cleanupError) throw new Error("No se pudieron eliminar los datos sociales. La cuenta sigue activa.");
  const { error: deleteError } = await admin.auth.admin.deleteUser(user.id);
  if (deleteError) throw new Error("Se eliminaron los datos sociales, pero no se pudo cerrar la cuenta. Inténtalo de nuevo.");
  return json({ ok: true });
}

Deno.serve(async (request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (request.method !== "POST") return json({ error: "Método no permitido." }, 405);

  try {
    const contentLength = Number(request.headers.get("content-length") ?? 0);
    if (contentLength > 16_384) return json({ error: "Solicitud demasiado grande." }, 413);
    const body = await request.json() as Record<string, unknown>;
    const action = body.action;

    if (action === "register") {
      const displayName = validateDisplayName(body.display_name);
      const password = validatePassword(body.password);
      return json(await register(displayName, password));
    }

    if (action === "sign_in") {
      const displayName = validateDisplayName(body.display_name);
      const password = validatePassword(body.password);
      return await signIn(displayName, password, request);
    }

    if (action === "change_password") {
      const currentPassword = validatePassword(body.current_password);
      const newPassword = validatePassword(body.new_password);
      if (currentPassword === newPassword) throw new Error("La nueva contraseña debe ser diferente.");
      return await changePassword(request, currentPassword, newPassword);
    }

    if (action === "update_name") {
      const displayName = validateDisplayName(body.display_name);
      return await updateName(request, displayName);
    }

    if (action === "delete_account") {
      const password = validatePassword(body.password);
      return await deleteAccount(request, password);
    }

    return json({ error: "Acción de Friki Auth desconocida." }, 400);
  } catch (error) {
    const message = error instanceof Error ? error.message : "No se pudo completar la solicitud.";
    const status = message.includes("Missing server configuration") ? 500 : 400;
    return json({ error: message }, status);
  }
});
