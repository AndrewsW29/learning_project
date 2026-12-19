-- The client profile id of each of the person's client memberships (membership id -> client id), so /me can
-- tell an app which id to use in /clients/{client_id}.
CREATE FUNCTION me_client_profiles(uid uuid) RETURNS TABLE (membership_id uuid, client_id uuid)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT cp.membership_id, cp.id FROM client_profiles cp
  JOIN gym_memberships gm ON gm.id = cp.membership_id
  WHERE gm.user_id = uid AND cp.deleted_at IS NULL
$$;
