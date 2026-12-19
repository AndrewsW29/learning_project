-- The signed-in person ("/me"): their user row, every gym they belong to, and whether they are a platform
-- admin. SECURITY DEFINER because users and memberships are tenant scoped and /me spans gyms.
CREATE FUNCTION me_user(subject text) RETURNS SETOF users
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT * FROM users WHERE auth_subject = subject AND deleted_at IS NULL
$$;

CREATE FUNCTION me_memberships(uid uuid) RETURNS SETOF gym_memberships
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT gm.* FROM gym_memberships gm JOIN gyms g ON g.id = gm.gym_id
  WHERE gm.user_id = uid AND gm.status <> 'ended' AND g.deleted_at IS NULL
  ORDER BY gm.created_at, gm.id
$$;

CREATE FUNCTION me_is_platform_admin(uid uuid) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT EXISTS (SELECT 1 FROM platform_admins WHERE user_id = uid)
$$;

CREATE FUNCTION me_update(
  uid uuid, new_full_name text, new_preferred_name text, new_phone text, new_locale text,
  new_display_units text) RETURNS SETOF users
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
  UPDATE users SET full_name = new_full_name, preferred_name = new_preferred_name, phone = new_phone,
         locale = new_locale, display_units = new_display_units, updated_at = now()
  WHERE id = uid AND deleted_at IS NULL
  RETURNING *
$$;
