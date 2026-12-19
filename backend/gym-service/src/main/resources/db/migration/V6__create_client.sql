-- Creates a client: the user (when the email is new), a client membership and the profile, in one
-- transaction. SECURITY DEFINER because inserting a user is not allowed by the tenant policy before the
-- person has a membership. When the creator is an active trainer or nutritionist of the gym they are
-- assigned to the new client, so they can see it. A person who is already a client here raises
-- unique_violation (409).
CREATE FUNCTION create_client(
  target_gym uuid, creator_user uuid, client_email text, client_name text, client_preferred text,
  client_phone text, birth date, sex sex_for_formulas, gender text, height numeric,
  experience experience_level, days smallint, equipment equipment_access, activity activity_level,
  emergency_name text, emergency_phone text, client_notes text) RETURNS uuid
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE person uuid; membership uuid; profile uuid; staff record;
BEGIN
  SELECT id INTO person FROM users WHERE lower(client_email) = lower(email) AND deleted_at IS NULL;
  IF person IS NULL THEN
    INSERT INTO users (email, full_name, preferred_name, phone)
    VALUES (client_email, client_name, client_preferred, client_phone) RETURNING id INTO person;
  ELSIF EXISTS (SELECT 1 FROM gym_memberships WHERE gym_id = target_gym AND user_id = person AND role = 'client') THEN
    RAISE EXCEPTION 'already a client' USING ERRCODE = '23505';
  END IF;
  INSERT INTO gym_memberships (gym_id, user_id, role, status)
  VALUES (target_gym, person, 'client', 'active') RETURNING id INTO membership;
  INSERT INTO client_profiles (gym_id, membership_id, date_of_birth, sex_for_formulas, gender_identity, height_cm,
                               training_experience, days_per_week, equipment_access, activity_level,
                               emergency_contact_name, emergency_contact_phone, notes)
  VALUES (target_gym, membership, birth, sex, gender, height, experience, days, equipment, activity,
          emergency_name, emergency_phone, client_notes) RETURNING id INTO profile;
  FOR staff IN SELECT id, role FROM gym_memberships
               WHERE gym_id = target_gym AND user_id = creator_user AND status = 'active'
                 AND role IN ('trainer', 'nutritionist') LIMIT 1 LOOP
    INSERT INTO client_staff_assignments (gym_id, client_id, staff_membership_id, assignment_role)
    VALUES (target_gym, profile, staff.id, staff.role);
  END LOOP;
  RETURN profile;
END $$;
