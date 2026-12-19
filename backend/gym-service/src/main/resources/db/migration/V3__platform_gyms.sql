-- Platform-level gym operations. SECURITY DEFINER because the gyms and users tables are tenant
-- scoped, and listing or creating gyms is not tied to one gym (platform admins only; the API checks the role).
CREATE FUNCTION platform_list_gyms(
  q text, after_created timestamptz, after_id uuid, page_size int) RETURNS SETOF gyms
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT * FROM gyms
  WHERE deleted_at IS NULL
    AND (q IS NULL OR name ILIKE '%' || q || '%' OR slug ILIKE '%' || q || '%')
    AND (after_created IS NULL OR (created_at, id) < (after_created, after_id))
  ORDER BY created_at DESC, id DESC
  LIMIT page_size
$$;

-- Creates the gym and invites its first admin (a user row is created when the email is new).
-- A taken slug raises unique_violation, which the API turns into 409.
CREATE FUNCTION platform_create_gym(
  gym_id uuid, gym_name text, gym_slug text, gym_timezone text, gym_country char(2),
  gym_units text, gym_settings jsonb, admin_email text) RETURNS void
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE admin_id uuid;
BEGIN
  INSERT INTO gyms (id, name, slug, timezone, country_code, default_units, settings)
  VALUES (gym_id, gym_name, gym_slug, gym_timezone, gym_country, gym_units, gym_settings);
  SELECT id INTO admin_id FROM users WHERE lower(email) = lower(admin_email) AND deleted_at IS NULL;
  IF admin_id IS NULL THEN
    INSERT INTO users (email, full_name) VALUES (admin_email, split_part(admin_email, '@', 1))
    RETURNING id INTO admin_id;
  END IF;
  INSERT INTO gym_memberships (gym_id, user_id, role, status)
  VALUES (gym_id, admin_id, 'gym_admin', 'invited');
END $$;
