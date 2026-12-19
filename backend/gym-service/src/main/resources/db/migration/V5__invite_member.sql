-- Invites a person to a gym as staff. SECURITY DEFINER because inserting a user row is not allowed by the
-- tenant policy before the person has a membership. Reuses the user when the email already exists (the same
-- person can work in several gyms). A person who already has a membership in this gym raises
-- unique_violation, which the API turns into 409.
CREATE FUNCTION invite_member(
  target_gym uuid, invitee_email text, invitee_name text, member_role gym_role) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE person uuid; membership uuid;
BEGIN
  SELECT id INTO person FROM users WHERE lower(email) = lower(invitee_email) AND deleted_at IS NULL;
  IF person IS NULL THEN
    INSERT INTO users (email, full_name) VALUES (invitee_email, invitee_name) RETURNING id INTO person;
  ELSIF EXISTS (SELECT 1 FROM gym_memberships WHERE gym_id = target_gym AND user_id = person) THEN
    RAISE EXCEPTION 'already a member' USING ERRCODE = '23505';
  END IF;
  INSERT INTO gym_memberships (gym_id, user_id, role, status)
  VALUES (target_gym, person, member_role, 'invited') RETURNING id INTO membership;
  RETURN membership;
END $$;
