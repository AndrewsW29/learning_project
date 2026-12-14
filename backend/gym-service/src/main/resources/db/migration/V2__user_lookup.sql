-- Resolves the signed-in person (token subject) to their user id. SECURITY DEFINER because the users
-- table is only visible through a gym membership, and some calls (for example registering a phone)
-- are not tied to one gym.
CREATE FUNCTION user_id_for_subject(subject text) RETURNS uuid
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT id FROM users WHERE auth_subject = subject AND deleted_at IS NULL
$$;
