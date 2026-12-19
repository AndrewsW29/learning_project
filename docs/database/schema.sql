-- =====================================================================
-- Gym and bodybuilding platform: PostgreSQL 16 schema
-- =====================================================================
-- Conventions
--   * Every table that belongs to a gym carries gym_id. Row-level security at
--     the bottom isolates tenants. A NULL gym_id on shared reference tables
--     (exercises, foods, rules, training styles ...) means "platform default".
--   * Client-owned tables point at client_profiles through a composite key
--     (gym_id, client_id), so a row can never mix two gyms.
--   * Units are stored metric: kg, cm, m, kcal, grams. Convert at display time.
--   * Measurements are append-only time series: insert a new row, never overwrite.
--   * Derived numbers live in calculated_metrics with formula code and version.
--   * Primary keys are UUIDs so mobile apps can create rows offline.
-- =====================================================================

BEGIN;

-- ---------------------------------------------------------------------
-- Helper functions
-- ---------------------------------------------------------------------
CREATE FUNCTION app_gym_id() RETURNS uuid
LANGUAGE sql STABLE AS $$
  SELECT NULLIF(current_setting('app.current_gym_id', true), '')::uuid
$$;

CREATE FUNCTION set_updated_at() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  NEW.updated_at := now();
  RETURN NEW;
END $$;

-- ---------------------------------------------------------------------
-- Enumerated types
-- ---------------------------------------------------------------------
CREATE TYPE gym_role              AS ENUM ('gym_admin', 'trainer', 'nutritionist', 'client');
CREATE TYPE membership_status     AS ENUM ('invited', 'active', 'paused', 'ended');
CREATE TYPE sex_for_formulas      AS ENUM ('male', 'female');
CREATE TYPE experience_level      AS ENUM ('beginner', 'intermediate', 'advanced');
CREATE TYPE equipment_access      AS ENUM ('full_gym', 'home_basic', 'bodyweight');
CREATE TYPE activity_level        AS ENUM ('sedentary', 'light', 'moderate', 'very_active', 'extra_active');
CREATE TYPE body_region           AS ENUM ('neck', 'shoulder', 'elbow', 'wrist', 'chest', 'upper_back',
                                           'lower_back', 'core', 'hip', 'knee', 'ankle');
CREATE TYPE injury_status         AS ENUM ('active', 'recovering', 'resolved');
CREATE TYPE restriction_kind      AS ENUM ('allergy', 'intolerance', 'diet', 'exclusion');
CREATE TYPE screening_type        AS ENUM ('par_q_plus', 'custom');
CREATE TYPE body_fat_method       AS ENUM ('navy_tape', 'caliper', 'smart_scale', 'inbody', 'dexa', 'other');
CREATE TYPE measurement_source    AS ENUM ('manual', 'smart_scale', 'scanner', 'wearable_import');
CREATE TYPE circumference_site    AS ENUM ('neck', 'shoulders', 'chest', 'waist', 'hip',
                                           'left_arm', 'right_arm', 'left_forearm', 'right_forearm',
                                           'left_thigh', 'right_thigh', 'left_calf', 'right_calf');
CREATE TYPE skinfold_site         AS ENUM ('chest', 'abdomen', 'thigh', 'triceps', 'subscapular',
                                           'suprailiac', 'midaxillary');
CREATE TYPE photo_angle           AS ENUM ('front', 'side', 'back');
CREATE TYPE photo_visibility      AS ENUM ('private', 'coach', 'gym');
CREATE TYPE goal_type             AS ENUM ('strength', 'bulk', 'cut', 'recomp', 'endurance', 'power', 'general_health');
CREATE TYPE goal_status           AS ENUM ('active', 'achieved', 'abandoned');
CREATE TYPE nutrition_phase       AS ENUM ('cut', 'maintenance', 'lean_bulk', 'recomp');
CREATE TYPE diet_pattern          AS ENUM ('balanced', 'high_protein', 'vegetarian', 'vegan', 'low_carb',
                                           'keto', 'mediterranean', 'gluten_free');
CREATE TYPE bmr_method            AS ENUM ('mifflin_st_jeor', 'katch_mcardle', 'manual');
CREATE TYPE exercise_category     AS ENUM ('strength', 'cardio', 'mobility', 'plyometric');
CREATE TYPE movement_pattern      AS ENUM ('squat', 'hinge', 'push', 'pull', 'carry', 'lunge', 'core', 'other');
CREATE TYPE exercise_mechanics    AS ENUM ('compound', 'isolation');
CREATE TYPE logging_type          AS ENUM ('weight_reps', 'reps_only', 'time', 'distance_time');
CREATE TYPE muscle_role           AS ENUM ('primary', 'secondary');
CREATE TYPE program_status        AS ENUM ('draft', 'active', 'archived');
CREATE TYPE meal_type             AS ENUM ('breakfast', 'lunch', 'dinner', 'snack', 'pre_workout', 'post_workout');
CREATE TYPE day_type              AS ENUM ('training', 'rest', 'any');
CREATE TYPE food_source           AS ENUM ('usda_fdc', 'branded', 'custom', 'imported');
CREATE TYPE log_source            AS ENUM ('manual', 'barcode', 'plan');
CREATE TYPE rule_severity         AS ENUM ('info', 'suggestion', 'safety');
CREATE TYPE recommendation_status AS ENUM ('pending', 'approved', 'edited', 'dismissed', 'applied', 'expired');
CREATE TYPE consent_type          AS ENUM ('terms', 'health_data', 'progress_photos', 'marketing');
CREATE TYPE data_request_type     AS ENUM ('export', 'erasure');
CREATE TYPE request_status        AS ENUM ('open', 'in_progress', 'done', 'rejected');

-- =====================================================================
-- MODULE 1: Identity and access
-- =====================================================================
CREATE TABLE gyms (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  name         text NOT NULL,
  slug         text NOT NULL UNIQUE,
  timezone     text NOT NULL DEFAULT 'UTC',
  country_code char(2),
  default_units text NOT NULL DEFAULT 'metric' CHECK (default_units IN ('metric', 'imperial')),
  settings     jsonb NOT NULL DEFAULT '{}'::jsonb,   -- check-in cadence, rule thresholds, formula defaults
  created_at   timestamptz NOT NULL DEFAULT now(),
  updated_at   timestamptz NOT NULL DEFAULT now(),
  deleted_at   timestamptz
);

CREATE TABLE users (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  email          text NOT NULL,
  full_name      text NOT NULL,
  preferred_name text,
  phone          text,
  locale         text NOT NULL DEFAULT 'en',
  display_units  text CHECK (display_units IN ('metric', 'imperial')),
  auth_subject   text UNIQUE,            -- id from the identity provider; no passwords stored here
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now(),
  deleted_at     timestamptz
);
CREATE UNIQUE INDEX users_email_lower_key ON users (lower(email));

CREATE TABLE platform_admins (
  user_id    uuid PRIMARY KEY REFERENCES users (id),
  created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE gym_memberships (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id     uuid NOT NULL REFERENCES gyms (id),
  user_id    uuid NOT NULL REFERENCES users (id),
  role       gym_role NOT NULL,
  status     membership_status NOT NULL DEFAULT 'active',
  joined_at  timestamptz NOT NULL DEFAULT now(),
  ended_at   timestamptz,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (gym_id, user_id, role),
  UNIQUE (gym_id, id)
);
CREATE INDEX gym_memberships_user_idx ON gym_memberships (user_id);

CREATE TABLE client_profiles (
  id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                  uuid NOT NULL REFERENCES gyms (id),
  membership_id           uuid NOT NULL UNIQUE,
  date_of_birth           date NOT NULL,
  sex_for_formulas        sex_for_formulas NOT NULL,        -- "sex used for calculations"
  gender_identity         text,
  height_cm               numeric(4,1) NOT NULL CHECK (height_cm BETWEEN 100 AND 250),
  training_experience     experience_level NOT NULL DEFAULT 'beginner',
  days_per_week           smallint CHECK (days_per_week BETWEEN 1 AND 7),
  equipment_access        equipment_access NOT NULL DEFAULT 'full_gym',
  activity_level          activity_level NOT NULL DEFAULT 'light',
  emergency_contact_name  text,
  emergency_contact_phone text,
  notes                   text,
  created_at              timestamptz NOT NULL DEFAULT now(),
  updated_at              timestamptz NOT NULL DEFAULT now(),
  deleted_at              timestamptz,
  UNIQUE (gym_id, id),
  FOREIGN KEY (gym_id, membership_id) REFERENCES gym_memberships (gym_id, id)
);

CREATE FUNCTION check_client_membership() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  IF NOT EXISTS (SELECT 1 FROM gym_memberships
                  WHERE id = NEW.membership_id AND gym_id = NEW.gym_id AND role = 'client') THEN
    RAISE EXCEPTION 'membership % is not a client membership of gym %', NEW.membership_id, NEW.gym_id;
  END IF;
  RETURN NEW;
END $$;

CREATE TRIGGER client_profiles_role_check
  BEFORE INSERT OR UPDATE OF membership_id, gym_id ON client_profiles
  FOR EACH ROW EXECUTE FUNCTION check_client_membership();

CREATE TABLE client_staff_assignments (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id              uuid NOT NULL REFERENCES gyms (id),
  client_id           uuid NOT NULL,
  staff_membership_id uuid NOT NULL,
  assignment_role     gym_role NOT NULL CHECK (assignment_role IN ('trainer', 'nutritionist')),
  starts_on           date NOT NULL DEFAULT current_date,
  ends_on             date,
  created_at          timestamptz NOT NULL DEFAULT now(),
  CHECK (ends_on IS NULL OR ends_on >= starts_on),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, staff_membership_id) REFERENCES gym_memberships (gym_id, id)
);
CREATE INDEX client_staff_assignments_client_idx ON client_staff_assignments (client_id);
CREATE INDEX client_staff_assignments_staff_idx  ON client_staff_assignments (staff_membership_id);

-- =====================================================================
-- MODULE 2: Client health and body data
-- =====================================================================
CREATE TABLE health_screenings (
  id                         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                     uuid NOT NULL REFERENCES gyms (id),
  client_id                  uuid NOT NULL,
  screening_type             screening_type NOT NULL DEFAULT 'par_q_plus',
  answers                    jsonb NOT NULL,                  -- full answers, not just pass/fail
  any_yes                    boolean NOT NULL,
  clearance_required         boolean NOT NULL DEFAULT false,
  clearance_recorded_at      timestamptz,
  clearance_note             text,
  signed_at                  timestamptz NOT NULL,
  signed_name                text NOT NULL,
  created_at                 timestamptz NOT NULL DEFAULT now(),
  CHECK (clearance_recorded_at IS NULL OR clearance_required),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX health_screenings_client_idx ON health_screenings (client_id, signed_at DESC);

CREATE TABLE client_injuries (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id      uuid NOT NULL REFERENCES gyms (id),
  client_id   uuid NOT NULL,
  body_region body_region NOT NULL,
  side        text CHECK (side IN ('left', 'right', 'both')),
  status      injury_status NOT NULL DEFAULT 'active',
  notes       text,
  started_on  date,
  resolved_on date,
  created_at  timestamptz NOT NULL DEFAULT now(),
  updated_at  timestamptz NOT NULL DEFAULT now(),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX client_injuries_client_idx ON client_injuries (client_id) WHERE status <> 'resolved';

CREATE TABLE client_restrictions (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id     uuid NOT NULL REFERENCES gyms (id),
  client_id  uuid NOT NULL,
  kind       restriction_kind NOT NULL,
  label      text NOT NULL,             -- "peanut", "lactose", "vegetarian"
  notes      text,
  created_at timestamptz NOT NULL DEFAULT now(),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX client_restrictions_client_idx ON client_restrictions (client_id);

CREATE TABLE body_checkins (
  id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                uuid NOT NULL REFERENCES gyms (id),
  client_id             uuid NOT NULL,
  checkin_date          date NOT NULL,
  measured_at           timestamptz NOT NULL DEFAULT now(),
  measured_by           uuid,                                   -- staff membership, or null when self-reported
  source                measurement_source NOT NULL DEFAULT 'manual',
  context               text,                                   -- "morning, fasted"
  weight_kg             numeric(5,2) CHECK (weight_kg BETWEEN 20 AND 400),
  height_cm             numeric(4,1) CHECK (height_cm BETWEEN 100 AND 250),
  body_fat_pct          numeric(4,1) CHECK (body_fat_pct BETWEEN 2 AND 70),
  body_fat_method       body_fat_method,
  skeletal_muscle_kg    numeric(5,2) CHECK (skeletal_muscle_kg > 0),
  visceral_fat_level    smallint CHECK (visceral_fat_level BETWEEN 1 AND 59),
  resting_hr_bpm        smallint CHECK (resting_hr_bpm BETWEEN 25 AND 220),
  bp_systolic           smallint CHECK (bp_systolic BETWEEN 50 AND 260),
  bp_diastolic          smallint CHECK (bp_diastolic BETWEEN 30 AND 160),
  notes                 text,
  created_at            timestamptz NOT NULL DEFAULT now(),
  deleted_at            timestamptz,
  CHECK (body_fat_pct IS NULL OR body_fat_method IS NOT NULL),
  CHECK ((bp_systolic IS NULL) = (bp_diastolic IS NULL)),
  UNIQUE (gym_id, id),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, measured_by) REFERENCES gym_memberships (gym_id, id)
);
CREATE INDEX body_checkins_client_date_idx ON body_checkins (client_id, checkin_date DESC);

CREATE TABLE circumference_readings (
  checkin_id uuid NOT NULL,
  gym_id     uuid NOT NULL REFERENCES gyms (id),
  site       circumference_site NOT NULL,
  value_cm   numeric(5,1) NOT NULL CHECK (value_cm BETWEEN 5 AND 300),
  PRIMARY KEY (checkin_id, site),
  FOREIGN KEY (gym_id, checkin_id) REFERENCES body_checkins (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE skinfold_readings (
  checkin_id uuid NOT NULL,
  gym_id     uuid NOT NULL REFERENCES gyms (id),
  site       skinfold_site NOT NULL,
  value_mm   numeric(4,1) NOT NULL CHECK (value_mm BETWEEN 1 AND 100),
  PRIMARY KEY (checkin_id, site),
  FOREIGN KEY (gym_id, checkin_id) REFERENCES body_checkins (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE progress_photos (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id      uuid NOT NULL REFERENCES gyms (id),
  client_id   uuid NOT NULL,
  checkin_id  uuid,
  angle       photo_angle NOT NULL,
  storage_key text NOT NULL,                     -- private object storage key; serve with short-lived signed URLs
  taken_on    date NOT NULL DEFAULT current_date,
  visibility  photo_visibility NOT NULL DEFAULT 'private',
  created_at  timestamptz NOT NULL DEFAULT now(),
  deleted_at  timestamptz,
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, checkin_id) REFERENCES body_checkins (gym_id, id) ON DELETE SET NULL (checkin_id)
);
CREATE INDEX progress_photos_client_idx ON progress_photos (client_id, taken_on DESC);

-- =====================================================================
-- MODULE 3: Goals and training styles
-- =====================================================================
CREATE TABLE training_styles (
  id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                      uuid REFERENCES gyms (id),     -- null = platform default
  code                        text NOT NULL,
  name                        text NOT NULL,
  reps_min                    smallint NOT NULL CHECK (reps_min >= 1),
  reps_max                    smallint NOT NULL,
  pct_1rm_min                 smallint CHECK (pct_1rm_min BETWEEN 0 AND 100),
  pct_1rm_max                 smallint CHECK (pct_1rm_max BETWEEN 0 AND 100),
  rest_sec_min                smallint,
  rest_sec_max                smallint,
  weekly_sets_min             smallint,                      -- hard sets per muscle per week
  weekly_sets_max             smallint,
  min_sessions_per_muscle_week smallint,
  default_target_rir          numeric(2,1) CHECK (default_target_rir BETWEEN 0 AND 5),
  notes                       text,
  created_at                  timestamptz NOT NULL DEFAULT now(),
  updated_at                  timestamptz NOT NULL DEFAULT now(),
  CHECK (reps_max >= reps_min),
  CHECK (pct_1rm_max IS NULL OR pct_1rm_min IS NULL OR pct_1rm_max >= pct_1rm_min),
  CHECK (rest_sec_max IS NULL OR rest_sec_min IS NULL OR rest_sec_max >= rest_sec_min),
  CHECK (weekly_sets_max IS NULL OR weekly_sets_min IS NULL OR weekly_sets_max >= weekly_sets_min),
  UNIQUE (gym_id, id)
);
CREATE UNIQUE INDEX training_styles_code_key
  ON training_styles (COALESCE(gym_id, '00000000-0000-0000-0000-000000000000'::uuid), code);

CREATE TABLE goal_templates (
  id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                      uuid REFERENCES gyms (id),
  goal_type                   goal_type NOT NULL,
  default_training_style_id   uuid NOT NULL REFERENCES training_styles (id),
  default_nutrition_phase     nutrition_phase NOT NULL,
  cardio_sessions_per_week    smallint NOT NULL DEFAULT 0 CHECK (cardio_sessions_per_week BETWEEN 0 AND 14),
  weekly_weight_change_pct_min numeric(4,2),                 -- negative = loss
  weekly_weight_change_pct_max numeric(4,2),
  main_progress_metric        text,
  created_at                  timestamptz NOT NULL DEFAULT now(),
  CHECK (weekly_weight_change_pct_max IS NULL OR weekly_weight_change_pct_min IS NULL
         OR weekly_weight_change_pct_max >= weekly_weight_change_pct_min)
);
CREATE UNIQUE INDEX goal_templates_key
  ON goal_templates (COALESCE(gym_id, '00000000-0000-0000-0000-000000000000'::uuid), goal_type);

CREATE TABLE client_goals (
  id                       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                   uuid NOT NULL REFERENCES gyms (id),
  client_id                uuid NOT NULL,
  goal_type                goal_type NOT NULL,
  status                   goal_status NOT NULL DEFAULT 'active',
  start_date               date NOT NULL,
  target_date              date,
  start_weight_kg          numeric(5,2),
  start_body_fat_pct       numeric(4,1),
  target_weight_kg         numeric(5,2),
  target_body_fat_pct      numeric(4,1),
  training_style_id        uuid REFERENCES training_styles (id),
  nutrition_phase          nutrition_phase,
  cardio_sessions_per_week smallint CHECK (cardio_sessions_per_week BETWEEN 0 AND 14),
  set_by                   uuid,                                   -- staff membership
  notes                    text,
  created_at               timestamptz NOT NULL DEFAULT now(),
  updated_at               timestamptz NOT NULL DEFAULT now(),
  CHECK (target_date IS NULL OR target_date > start_date),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, set_by) REFERENCES gym_memberships (gym_id, id)
);
CREATE UNIQUE INDEX client_goals_one_active_idx ON client_goals (client_id) WHERE status = 'active';

-- =====================================================================
-- MODULE 4: Exercise library and workout logging
-- =====================================================================
CREATE TABLE muscles (
  id           smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  code         text NOT NULL UNIQUE,
  name         text NOT NULL,
  muscle_group text NOT NULL CHECK (muscle_group IN ('chest', 'back', 'shoulders', 'arms', 'legs', 'core'))
);

CREATE TABLE equipment (
  id   smallint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  code text NOT NULL UNIQUE,
  name text NOT NULL
);

CREATE TABLE exercises (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id           uuid REFERENCES gyms (id),                 -- null = platform exercise (read-only for gyms)
  name             text NOT NULL,
  category         exercise_category NOT NULL DEFAULT 'strength',
  movement_pattern movement_pattern NOT NULL DEFAULT 'other',
  mechanics        exercise_mechanics,
  is_unilateral    boolean NOT NULL DEFAULT false,
  logging_type     logging_type NOT NULL DEFAULT 'weight_reps',
  difficulty       experience_level NOT NULL DEFAULT 'beginner',
  instructions     text,
  video_url        text,
  cloned_from      uuid REFERENCES exercises (id),
  is_active        boolean NOT NULL DEFAULT true,
  created_at       timestamptz NOT NULL DEFAULT now(),
  updated_at       timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX exercises_name_key
  ON exercises (COALESCE(gym_id, '00000000-0000-0000-0000-000000000000'::uuid), lower(name));

-- link tables carry gym_id (null = platform) so row-level security needs no joins
CREATE TABLE exercise_muscles (
  exercise_id uuid NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
  muscle_id   smallint NOT NULL REFERENCES muscles (id),
  role        muscle_role NOT NULL,
  gym_id      uuid REFERENCES gyms (id),
  PRIMARY KEY (exercise_id, muscle_id)
);

CREATE TABLE exercise_equipment (
  exercise_id  uuid NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
  equipment_id smallint NOT NULL REFERENCES equipment (id),
  gym_id       uuid REFERENCES gyms (id),
  PRIMARY KEY (exercise_id, equipment_id)
);

CREATE TABLE exercise_contraindications (
  exercise_id uuid NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
  body_region body_region NOT NULL,
  note        text,
  gym_id      uuid REFERENCES gyms (id),
  PRIMARY KEY (exercise_id, body_region)
);

CREATE TABLE programs (
  id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id            uuid NOT NULL REFERENCES gyms (id),
  client_id         uuid,                                      -- null for templates
  name              text NOT NULL,
  goal_type         goal_type,
  training_style_id uuid REFERENCES training_styles (id),
  weeks             smallint CHECK (weeks BETWEEN 1 AND 52),
  is_template       boolean NOT NULL DEFAULT false,
  cloned_from       uuid REFERENCES programs (id),
  status            program_status NOT NULL DEFAULT 'draft',
  start_date        date,
  created_by        uuid,
  created_at        timestamptz NOT NULL DEFAULT now(),
  updated_at        timestamptz NOT NULL DEFAULT now(),
  CHECK (is_template = (client_id IS NULL)),
  UNIQUE (gym_id, id),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, created_by) REFERENCES gym_memberships (gym_id, id)
);
CREATE INDEX programs_client_idx ON programs (client_id) WHERE client_id IS NOT NULL;

CREATE TABLE program_days (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id     uuid NOT NULL REFERENCES gyms (id),
  program_id uuid NOT NULL,
  week_no    smallint NOT NULL DEFAULT 1 CHECK (week_no >= 1),
  day_no     smallint NOT NULL CHECK (day_no BETWEEN 1 AND 7),
  label      text NOT NULL,                                   -- "Push A"
  UNIQUE (gym_id, id),
  UNIQUE (program_id, week_no, day_no),
  FOREIGN KEY (gym_id, program_id) REFERENCES programs (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE program_day_exercises (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id          uuid NOT NULL REFERENCES gyms (id),
  program_day_id  uuid NOT NULL,
  exercise_id     uuid NOT NULL REFERENCES exercises (id),
  position        smallint NOT NULL CHECK (position >= 1),
  sets            smallint NOT NULL CHECK (sets >= 1),
  rep_min         smallint,
  rep_max         smallint,
  target_rir      numeric(2,1) CHECK (target_rir BETWEEN 0 AND 5),
  rest_sec        smallint,
  tempo           text,                                         -- "2-0-1-0"
  superset_group  smallint,
  progression_rule jsonb,                                       -- {"type":"double_progression","increment_kg":2.5}
  notes           text,
  CHECK (rep_min IS NULL OR rep_max IS NULL OR rep_max >= rep_min),
  UNIQUE (program_day_id, position),
  FOREIGN KEY (gym_id, program_day_id) REFERENCES program_days (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE workout_sessions (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),   -- the app may supply this when logging offline
  gym_id         uuid NOT NULL REFERENCES gyms (id),
  client_id      uuid NOT NULL,
  program_day_id uuid,                                         -- null for an unplanned workout
  started_at     timestamptz NOT NULL,
  ended_at       timestamptz,
  session_rpe    numeric(3,1) CHECK (session_rpe BETWEEN 1 AND 10),
  notes          text,
  created_at     timestamptz NOT NULL DEFAULT now(),
  CHECK (ended_at IS NULL OR ended_at >= started_at),
  UNIQUE (gym_id, id),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, program_day_id) REFERENCES program_days (gym_id, id) ON DELETE SET NULL (program_day_id)
);
CREATE INDEX workout_sessions_client_idx ON workout_sessions (client_id, started_at DESC);

CREATE TABLE set_logs (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id      uuid NOT NULL REFERENCES gyms (id),
  session_id  uuid NOT NULL,
  exercise_id uuid NOT NULL REFERENCES exercises (id),
  set_number  smallint NOT NULL CHECK (set_number >= 1),
  weight_kg   numeric(6,2) CHECK (weight_kg >= 0),
  reps        smallint CHECK (reps >= 0),
  rpe         numeric(3,1) CHECK (rpe BETWEEN 1 AND 10),
  duration_s  integer CHECK (duration_s >= 0),
  distance_m  numeric(8,1) CHECK (distance_m >= 0),
  is_warmup   boolean NOT NULL DEFAULT false,
  notes       text,
  logged_at   timestamptz NOT NULL DEFAULT now(),
  CHECK (reps IS NOT NULL OR duration_s IS NOT NULL OR distance_m IS NOT NULL),
  FOREIGN KEY (gym_id, session_id) REFERENCES workout_sessions (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX set_logs_session_idx  ON set_logs (session_id, exercise_id, set_number);
CREATE INDEX set_logs_exercise_idx ON set_logs (exercise_id, logged_at DESC);

-- =====================================================================
-- MODULE 5: Nutrition
-- =====================================================================
CREATE TABLE activity_levels (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id     uuid REFERENCES gyms (id),                        -- null = platform default
  level      activity_level NOT NULL,
  multiplier numeric(4,3) NOT NULL CHECK (multiplier BETWEEN 1.0 AND 2.5),
  label      text NOT NULL
);
CREATE UNIQUE INDEX activity_levels_key
  ON activity_levels (COALESCE(gym_id, '00000000-0000-0000-0000-000000000000'::uuid), level);

CREATE TABLE nutrition_plans (
  id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id              uuid NOT NULL REFERENCES gyms (id),
  client_id           uuid NOT NULL,
  phase               nutrition_phase NOT NULL,
  diet_pattern        diet_pattern NOT NULL DEFAULT 'balanced',
  kcal_target         integer NOT NULL CHECK (kcal_target BETWEEN 800 AND 8000),
  protein_g           numeric(6,1) NOT NULL CHECK (protein_g >= 0),
  fat_g               numeric(6,1) NOT NULL CHECK (fat_g >= 0),
  carb_g              numeric(6,1) NOT NULL CHECK (carb_g >= 0),
  fiber_g             numeric(5,1) CHECK (fiber_g >= 0),
  water_ml            integer CHECK (water_ml >= 0),
  meals_per_day       smallint CHECK (meals_per_day BETWEEN 1 AND 10),
  bmr_method          bmr_method NOT NULL DEFAULT 'mifflin_st_jeor',
  bmr_kcal            integer,
  activity_multiplier numeric(4,3),
  eating_window_start time,
  eating_window_end   time,
  start_date          date NOT NULL,
  end_date            date,
  created_by          uuid,
  notes               text,
  created_at          timestamptz NOT NULL DEFAULT now(),
  CHECK (end_date IS NULL OR end_date >= start_date),
  UNIQUE (gym_id, id),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, created_by) REFERENCES gym_memberships (gym_id, id)
);
-- one open plan per client: a new plan closes the old one
CREATE UNIQUE INDEX nutrition_plans_one_open_idx ON nutrition_plans (client_id) WHERE end_date IS NULL;
CREATE INDEX nutrition_plans_client_idx ON nutrition_plans (client_id, start_date DESC);

CREATE TABLE foods (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id         uuid REFERENCES gyms (id),                    -- null = platform food
  name           text NOT NULL,
  brand          text,
  source         food_source NOT NULL DEFAULT 'custom',
  source_id      text,                                         -- e.g. FoodData Central id
  kcal_per_100g  numeric(6,1) NOT NULL CHECK (kcal_per_100g >= 0),
  protein_g      numeric(5,1) NOT NULL DEFAULT 0 CHECK (protein_g >= 0),
  fat_g          numeric(5,1) NOT NULL DEFAULT 0 CHECK (fat_g >= 0),
  carb_g         numeric(5,1) NOT NULL DEFAULT 0 CHECK (carb_g >= 0),
  fiber_g        numeric(5,1) CHECK (fiber_g >= 0),
  sugar_g        numeric(5,1) CHECK (sugar_g >= 0),
  sodium_mg      numeric(7,1) CHECK (sodium_mg >= 0),
  tags           text[] NOT NULL DEFAULT '{}',                 -- 'vegan', 'gluten_free', 'contains_peanut'
  is_verified    boolean NOT NULL DEFAULT false,
  created_at     timestamptz NOT NULL DEFAULT now(),
  updated_at     timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX foods_source_key ON foods (source, source_id) WHERE source_id IS NOT NULL AND gym_id IS NULL;
CREATE INDEX foods_name_idx ON foods (lower(name));

CREATE TABLE food_servings (
  id      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  food_id uuid NOT NULL REFERENCES foods (id) ON DELETE CASCADE,
  label   text NOT NULL,                                       -- "1 cup cooked"
  grams   numeric(7,1) NOT NULL CHECK (grams > 0),
  gym_id  uuid REFERENCES gyms (id)
);

CREATE TABLE meal_templates (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id        uuid REFERENCES gyms (id),
  name          text NOT NULL,
  meal_type     meal_type,
  diet_patterns diet_pattern[] NOT NULL DEFAULT '{}',
  notes         text,
  created_at    timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE meal_template_items (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  meal_template_id uuid NOT NULL REFERENCES meal_templates (id) ON DELETE CASCADE,
  food_id          uuid NOT NULL REFERENCES foods (id),
  quantity_g       numeric(7,1) NOT NULL CHECK (quantity_g > 0),
  gym_id           uuid REFERENCES gyms (id)
);

CREATE TABLE meal_plan_days (
  id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id            uuid NOT NULL REFERENCES gyms (id),
  nutrition_plan_id uuid NOT NULL,
  day_type          day_type NOT NULL DEFAULT 'any',
  name              text,
  UNIQUE (gym_id, id),
  UNIQUE (nutrition_plan_id, day_type),
  FOREIGN KEY (gym_id, nutrition_plan_id) REFERENCES nutrition_plans (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE meal_plan_meals (
  id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id           uuid NOT NULL REFERENCES gyms (id),
  meal_plan_day_id uuid NOT NULL,
  position         smallint NOT NULL CHECK (position >= 1),
  name             text NOT NULL,
  meal_type        meal_type,
  target_time      time,
  meal_template_id uuid REFERENCES meal_templates (id),
  UNIQUE (gym_id, id),
  UNIQUE (meal_plan_day_id, position),
  FOREIGN KEY (gym_id, meal_plan_day_id) REFERENCES meal_plan_days (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE meal_plan_items (
  id                uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id            uuid NOT NULL REFERENCES gyms (id),
  meal_plan_meal_id uuid NOT NULL,
  food_id           uuid NOT NULL REFERENCES foods (id),
  quantity_g        numeric(7,1) NOT NULL CHECK (quantity_g > 0),
  FOREIGN KEY (gym_id, meal_plan_meal_id) REFERENCES meal_plan_meals (gym_id, id) ON DELETE CASCADE
);

CREATE TABLE food_log_entries (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id      uuid NOT NULL REFERENCES gyms (id),
  client_id   uuid NOT NULL,
  logged_at   timestamptz NOT NULL,
  meal_type   meal_type,
  food_id     uuid REFERENCES foods (id) ON DELETE SET NULL,
  description text,                                            -- free text if no food row
  quantity_g  numeric(7,1) NOT NULL CHECK (quantity_g > 0),
  -- snapshot at logging time: later edits to a food never rewrite history
  kcal        numeric(7,1) NOT NULL CHECK (kcal >= 0),
  protein_g   numeric(6,1) NOT NULL DEFAULT 0 CHECK (protein_g >= 0),
  fat_g       numeric(6,1) NOT NULL DEFAULT 0 CHECK (fat_g >= 0),
  carb_g      numeric(6,1) NOT NULL DEFAULT 0 CHECK (carb_g >= 0),
  source      log_source NOT NULL DEFAULT 'manual',
  notes       text,
  created_at  timestamptz NOT NULL DEFAULT now(),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX food_log_client_idx ON food_log_entries (client_id, logged_at DESC);

CREATE TABLE supplements (
  id       uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id   uuid REFERENCES gyms (id),
  name     text NOT NULL,
  category text,
  notes    text
);
CREATE UNIQUE INDEX supplements_name_key
  ON supplements (COALESCE(gym_id, '00000000-0000-0000-0000-000000000000'::uuid), lower(name));

CREATE TABLE client_supplements (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id        uuid NOT NULL REFERENCES gyms (id),
  client_id     uuid NOT NULL,
  supplement_id uuid NOT NULL REFERENCES supplements (id),
  dose          numeric(8,2),
  dose_unit     text,
  timing        text,
  start_date    date NOT NULL DEFAULT current_date,
  end_date      date,
  recorded_by   uuid,
  notes         text,
  CHECK (end_date IS NULL OR end_date >= start_date),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, recorded_by) REFERENCES gym_memberships (gym_id, id)
);

-- =====================================================================
-- MODULE 6: Progress and analytics
-- =====================================================================
CREATE TABLE calculated_metrics (
  id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id          uuid NOT NULL REFERENCES gyms (id),
  client_id       uuid NOT NULL,
  checkin_id      uuid,
  metric_code     text NOT NULL,                               -- body_fat_pct, bmi, lbm_kg, bmr_kcal, tdee_kcal, e1rm_kg ...
  value           numeric(12,3) NOT NULL,
  unit            text NOT NULL,
  formula_code    text NOT NULL,                               -- navy_male, mifflin_st_jeor, epley ...
  formula_version smallint NOT NULL DEFAULT 1,
  inputs          jsonb NOT NULL,                              -- snapshot of the inputs used
  computed_at     timestamptz NOT NULL DEFAULT now(),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, checkin_id) REFERENCES body_checkins (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX calculated_metrics_client_idx ON calculated_metrics (client_id, metric_code, computed_at DESC);

CREATE TABLE weekly_client_summaries (
  id                        uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                    uuid NOT NULL REFERENCES gyms (id),
  client_id                 uuid NOT NULL,
  week_start                date NOT NULL,                     -- Monday
  avg_weight_kg             numeric(5,2),
  weight_change_pct         numeric(5,2),                      -- vs previous week's average
  workouts_planned          smallint,
  workouts_done             smallint,
  nutrition_days_logged     smallint,
  nutrition_days_on_target  smallint,
  avg_kcal                  numeric(7,1),
  avg_protein_g             numeric(6,1),
  avg_session_rpe           numeric(3,1),
  computed_at               timestamptz NOT NULL DEFAULT now(),
  UNIQUE (client_id, week_start),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE
);

-- =====================================================================
-- MODULE 7: Rules and recommendations
-- =====================================================================
CREATE TABLE rules (
  id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id        uuid REFERENCES gyms (id),                     -- null = platform rule; a gym can override by code
  code          text NOT NULL,
  name          text NOT NULL,
  severity      rule_severity NOT NULL DEFAULT 'suggestion',
  applies_to    jsonb NOT NULL DEFAULT '{}'::jsonb,            -- {"goal_type":"cut"}
  condition     jsonb NOT NULL,
  action        jsonb NOT NULL,
  cooldown_days smallint NOT NULL DEFAULT 14 CHECK (cooldown_days >= 0),
  enabled       boolean NOT NULL DEFAULT true,
  created_at    timestamptz NOT NULL DEFAULT now(),
  updated_at    timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX rules_code_key
  ON rules (COALESCE(gym_id, '00000000-0000-0000-0000-000000000000'::uuid), code);

CREATE TABLE rule_evaluations (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id       uuid NOT NULL REFERENCES gyms (id),
  rule_id      uuid NOT NULL REFERENCES rules (id) ON DELETE CASCADE,
  client_id    uuid NOT NULL,
  evaluated_at timestamptz NOT NULL DEFAULT now(),
  matched      boolean NOT NULL,
  inputs       jsonb NOT NULL,
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE
);
CREATE INDEX rule_evaluations_idx ON rule_evaluations (rule_id, client_id, evaluated_at DESC);

CREATE TABLE recommendations (
  id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id                  uuid NOT NULL REFERENCES gyms (id),
  client_id               uuid NOT NULL,
  rule_id                 uuid NOT NULL REFERENCES rules (id),
  severity                rule_severity NOT NULL,
  message                 text NOT NULL,
  suggested_change        jsonb,
  inputs                  jsonb NOT NULL,                     -- why it fired, shown to coach and client
  status                  recommendation_status NOT NULL DEFAULT 'pending',
  reviewed_by             uuid,
  reviewed_at             timestamptz,
  applied_at              timestamptz,
  produced_nutrition_plan_id uuid REFERENCES nutrition_plans (id),
  produced_program_id     uuid REFERENCES programs (id),
  expires_at              timestamptz,
  created_at              timestamptz NOT NULL DEFAULT now(),
  FOREIGN KEY (gym_id, client_id) REFERENCES client_profiles (gym_id, id) ON DELETE CASCADE,
  FOREIGN KEY (gym_id, reviewed_by) REFERENCES gym_memberships (gym_id, id)
);
CREATE INDEX recommendations_client_idx ON recommendations (client_id, status, created_at DESC);

-- =====================================================================
-- MODULE 8: Compliance and audit
-- =====================================================================
CREATE TABLE consents (
  id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id         uuid NOT NULL REFERENCES gyms (id),
  user_id        uuid NOT NULL REFERENCES users (id),
  consent_type   consent_type NOT NULL,
  granted        boolean NOT NULL,
  policy_version text NOT NULL,
  recorded_at    timestamptz NOT NULL DEFAULT now(),
  ip_address     inet
);
CREATE INDEX consents_user_idx ON consents (user_id, consent_type, recorded_at DESC);

CREATE TABLE audit_log (
  id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  gym_id        uuid REFERENCES gyms (id),
  actor_user_id uuid REFERENCES users (id),
  actor_role    text,
  action        text NOT NULL,                                 -- 'view_client', 'export', 'support_access' ...
  entity_table  text,
  entity_id     uuid,
  client_id     uuid,
  reason        text,                                          -- required for platform support access
  metadata      jsonb NOT NULL DEFAULT '{}'::jsonb,
  ip_address    inet,
  created_at    timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX audit_log_client_idx ON audit_log (client_id, created_at DESC);

CREATE FUNCTION forbid_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
  RAISE EXCEPTION 'audit_log is append-only';
END $$;

CREATE TRIGGER audit_log_append_only
  BEFORE UPDATE OR DELETE ON audit_log
  FOR EACH ROW EXECUTE FUNCTION forbid_mutation();

CREATE TABLE data_requests (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id       uuid NOT NULL REFERENCES gyms (id),
  user_id      uuid NOT NULL REFERENCES users (id),
  request_type data_request_type NOT NULL,
  status       request_status NOT NULL DEFAULT 'open',
  requested_at timestamptz NOT NULL DEFAULT now(),
  completed_at timestamptz,
  notes        text
);

-- =====================================================================
-- Notifications, push registrations and data exports
-- =====================================================================
CREATE TABLE notifications (
  id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id       uuid NOT NULL REFERENCES gyms (id),
  user_id      uuid NOT NULL REFERENCES users (id),
  kind         text NOT NULL CHECK (kind IN ('injury_recorded', 'recommendation_approved', 'staff_invited', 'data_request_update')),
  title        text NOT NULL,
  body         text NOT NULL,
  related_type text,
  related_id   uuid,
  created_at   timestamptz NOT NULL DEFAULT now(),
  read_at      timestamptz
);
CREATE INDEX notifications_user_unread ON notifications (user_id, created_at DESC) WHERE read_at IS NULL;

-- A phone belongs to a person, not to one gym, so this table has no gym_id and no tenant policy.
-- The application only reads and writes the rows of the signed-in user.
CREATE TABLE device_tokens (
  id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id    uuid NOT NULL REFERENCES users (id),
  platform   text NOT NULL CHECK (platform IN ('ios', 'android')),
  token      text NOT NULL,
  created_at timestamptz NOT NULL DEFAULT now(),
  updated_at timestamptz NOT NULL DEFAULT now(),
  UNIQUE (platform, token)
);

CREATE TABLE data_exports (
  id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
  gym_id      uuid NOT NULL REFERENCES gyms (id),
  request_id  uuid NOT NULL REFERENCES data_requests (id),
  storage_key text,
  status      text NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'ready', 'failed')),
  created_at  timestamptz NOT NULL DEFAULT now(),
  expires_at  timestamptz
);

-- Resolves the signed-in person (token subject) to their user id. SECURITY DEFINER because the users
-- table is only visible through a gym membership, and some calls (for example registering a phone)
-- are not tied to one gym.
CREATE FUNCTION user_id_for_subject(subject text) RETURNS uuid
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT id FROM users WHERE auth_subject = subject AND deleted_at IS NULL
$$;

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

-- The client profile id of each of the person's client memberships (membership id -> client id), so /me can
-- tell an app which id to use in /clients/{client_id}.
CREATE FUNCTION me_client_profiles(uid uuid) RETURNS TABLE (membership_id uuid, client_id uuid)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT cp.membership_id, cp.id FROM client_profiles cp
  JOIN gym_memberships gm ON gm.id = cp.membership_id
  WHERE gm.user_id = uid AND cp.deleted_at IS NULL
$$;

-- =====================================================================
-- Views used by the progress screens and the rules engine
-- =====================================================================

-- Estimated 1RM per working set (Epley and Brzycki). Sets above 10 reps are low confidence.
CREATE VIEW v_set_e1rm AS
SELECT s.id AS set_id,
       ws.gym_id,
       ws.client_id,
       s.exercise_id,
       s.session_id,
       ws.started_at,
       s.weight_kg,
       s.reps,
       round(s.weight_kg * (1 + s.reps / 30.0), 1)                       AS e1rm_epley_kg,
       CASE WHEN s.reps < 37 THEN round(s.weight_kg * 36.0 / (37 - s.reps), 1) END AS e1rm_brzycki_kg,
       (s.reps > 10)                                                      AS low_confidence
FROM set_logs s
JOIN workout_sessions ws ON ws.gym_id = s.gym_id AND ws.id = s.session_id
WHERE NOT s.is_warmup AND s.weight_kg > 0 AND s.reps BETWEEN 1 AND 30;

-- Weekly hard sets per muscle: primary muscle counts 1, secondary counts 0.5
CREATE VIEW v_weekly_muscle_sets AS
SELECT ws.gym_id,
       ws.client_id,
       date_trunc('week', ws.started_at)::date AS week_start,
       m.code                                  AS muscle,
       sum(CASE em.role WHEN 'primary' THEN 1.0 ELSE 0.5 END) AS weekly_sets
FROM set_logs s
JOIN workout_sessions ws   ON ws.gym_id = s.gym_id AND ws.id = s.session_id
JOIN exercise_muscles em   ON em.exercise_id = s.exercise_id
JOIN muscles m             ON m.id = em.muscle_id
WHERE NOT s.is_warmup
GROUP BY ws.gym_id, ws.client_id, date_trunc('week', ws.started_at)::date, m.code;

-- Weekly average body weight and week-over-week change
CREATE VIEW v_weight_trend AS
WITH weekly AS (
  SELECT gym_id, client_id,
         date_trunc('week', checkin_date)::date AS week_start,
         avg(weight_kg)                         AS avg_weight_kg
  FROM body_checkins
  WHERE weight_kg IS NOT NULL AND deleted_at IS NULL
  GROUP BY gym_id, client_id, date_trunc('week', checkin_date)::date
)
SELECT gym_id, client_id, week_start,
       round(avg_weight_kg, 2) AS avg_weight_kg,
       round(100 * (avg_weight_kg - lag(avg_weight_kg) OVER w) / NULLIF(lag(avg_weight_kg) OVER w, 0), 2)
         AS weekly_change_pct
FROM weekly
WINDOW w AS (PARTITION BY client_id ORDER BY week_start);

-- Daily food totals against the plan that was open that day
CREATE VIEW v_nutrition_days AS
WITH days AS (
  SELECT f.gym_id, f.client_id,
         (f.logged_at AT TIME ZONE g.timezone)::date AS day,
         sum(f.kcal)      AS kcal,
         sum(f.protein_g) AS protein_g,
         sum(f.fat_g)     AS fat_g,
         sum(f.carb_g)    AS carb_g
  FROM food_log_entries f
  JOIN gyms g ON g.id = f.gym_id
  GROUP BY f.gym_id, f.client_id, (f.logged_at AT TIME ZONE g.timezone)::date
)
SELECT d.*,
       p.kcal_target,
       p.protein_g AS protein_target_g,
       (abs(d.kcal - p.kcal_target) <= 0.10 * p.kcal_target AND d.protein_g >= 0.90 * p.protein_g) AS on_target
FROM days d
LEFT JOIN nutrition_plans p
       ON p.client_id = d.client_id
      AND d.day >= p.start_date
      AND (p.end_date IS NULL OR d.day <= p.end_date);

-- =====================================================================
-- Reference data and platform defaults (gym_id is null)
-- =====================================================================
INSERT INTO activity_levels (gym_id, level, multiplier, label) VALUES
  (NULL, 'sedentary',    1.200, 'Little or no exercise'),
  (NULL, 'light',        1.375, 'Light exercise 1 to 3 days a week'),
  (NULL, 'moderate',     1.550, 'Moderate exercise 3 to 5 days a week'),
  (NULL, 'very_active',  1.725, 'Hard exercise 6 to 7 days a week'),
  (NULL, 'extra_active', 1.900, 'Very hard exercise or a physical job');

INSERT INTO muscles (code, name, muscle_group) VALUES
  ('chest', 'Chest', 'chest'),
  ('lats', 'Latissimus dorsi', 'back'),
  ('upper_back', 'Upper back', 'back'),
  ('traps', 'Trapezius', 'back'),
  ('lower_back', 'Lower back', 'back'),
  ('front_delts', 'Front deltoids', 'shoulders'),
  ('side_delts', 'Side deltoids', 'shoulders'),
  ('rear_delts', 'Rear deltoids', 'shoulders'),
  ('biceps', 'Biceps', 'arms'),
  ('triceps', 'Triceps', 'arms'),
  ('forearms', 'Forearms', 'arms'),
  ('quadriceps', 'Quadriceps', 'legs'),
  ('hamstrings', 'Hamstrings', 'legs'),
  ('glutes', 'Glutes', 'legs'),
  ('calves', 'Calves', 'legs'),
  ('adductors', 'Adductors', 'legs'),
  ('abs', 'Abdominals', 'core'),
  ('obliques', 'Obliques', 'core');

INSERT INTO equipment (code, name) VALUES
  ('barbell', 'Barbell'), ('dumbbell', 'Dumbbell'), ('cable', 'Cable machine'),
  ('machine', 'Machine'), ('bodyweight', 'Bodyweight'), ('kettlebell', 'Kettlebell'),
  ('resistance_band', 'Resistance band'), ('bench', 'Bench'), ('pull_up_bar', 'Pull-up bar');

-- Training styles: starting defaults, editable. Strength and power rows are coaching conventions.
INSERT INTO training_styles
  (gym_id, code, name, reps_min, reps_max, pct_1rm_min, pct_1rm_max, rest_sec_min, rest_sec_max,
   weekly_sets_min, weekly_sets_max, min_sessions_per_muscle_week, default_target_rir, notes) VALUES
  (NULL, 'strength',    'Strength',          1, 6,  80, 95, 120, 300, NULL, NULL, NULL, 2,    'Heavy loads, long rests. Convention, not a single source.'),
  (NULL, 'hypertrophy', 'Hypertrophy',       6, 15, 70, 80,  60, 180, 10,   20,   2,    2,    'Most reps 6 to 12. Weekly sets 10 to 20 per muscle.'),
  (NULL, 'endurance',   'Muscular endurance', 15, 30, 40, 60,  0,  90, NULL, NULL, NULL, NULL, 'Light loads, high reps, short rests.'),
  (NULL, 'power',       'Power',             1, 5,  0,  60,  NULL, NULL, NULL, NULL, NULL, NULL, 'Light-load method: 0 to 60 lower body, 30 to 60 upper body, moved fast.');

INSERT INTO goal_templates
  (gym_id, goal_type, default_training_style_id, default_nutrition_phase, cardio_sessions_per_week,
   weekly_weight_change_pct_min, weekly_weight_change_pct_max, main_progress_metric)
SELECT NULL, v.goal_type::goal_type, ts.id, v.phase::nutrition_phase, v.cardio, v.wmin, v.wmax, v.metric
FROM (VALUES
  ('strength',       'strength',    'maintenance', 1, NULL::numeric, NULL::numeric, 'estimated 1RM on key lifts'),
  ('bulk',           'hypertrophy', 'lean_bulk',   1, 0.10,  0.50, 'lean mass, weekly weight gain, weekly hard sets'),
  ('cut',            'hypertrophy', 'cut',         2, -1.00, -0.50, 'body fat %, waist, weight lost per week'),
  ('recomp',         'hypertrophy', 'recomp',      2, -0.25, 0.00, 'waist down, weight steady, lifts up'),
  ('endurance',      'endurance',   'maintenance', 3, NULL, NULL, 'reps at a fixed load, session time'),
  ('power',          'power',       'maintenance', 1, NULL, NULL, 'jump height or bar speed'),
  ('general_health', 'hypertrophy', 'maintenance', 2, NULL, NULL, 'adherence and weight trend')
) AS v(goal_type, style_code, phase, cardio, wmin, wmax, metric)
JOIN training_styles ts ON ts.code = v.style_code AND ts.gym_id IS NULL;

INSERT INTO supplements (gym_id, name, category, notes) VALUES
  (NULL, 'Creatine monohydrate', 'performance', 'Dose set by the coach, not by the app'),
  (NULL, 'Caffeine',             'performance', 'Dose set by the coach, not by the app'),
  (NULL, 'Beta-alanine',         'performance', 'Dose set by the coach, not by the app'),
  (NULL, 'Whey protein powder',  'protein',     'Counts toward the protein target');

-- Starter exercises
INSERT INTO exercises (gym_id, name, category, movement_pattern, mechanics, is_unilateral, logging_type, difficulty)
VALUES
  (NULL, 'Barbell bench press',          'strength', 'push',  'compound',  false, 'weight_reps',   'beginner'),
  (NULL, 'Incline dumbbell press',       'strength', 'push',  'compound',  false, 'weight_reps',   'beginner'),
  (NULL, 'Seated dumbbell shoulder press','strength','push',  'compound',  false, 'weight_reps',   'beginner'),
  (NULL, 'Cable lateral raise',          'strength', 'push',  'isolation', true,  'weight_reps',   'beginner'),
  (NULL, 'Triceps pushdown',             'strength', 'push',  'isolation', false, 'weight_reps',   'beginner'),
  (NULL, 'Barbell back squat',           'strength', 'squat', 'compound',  false, 'weight_reps',   'intermediate'),
  (NULL, 'Romanian deadlift',            'strength', 'hinge', 'compound',  false, 'weight_reps',   'intermediate'),
  (NULL, 'Barbell row',                  'strength', 'pull',  'compound',  false, 'weight_reps',   'intermediate'),
  (NULL, 'Pull-up',                      'strength', 'pull',  'compound',  false, 'weight_reps',   'intermediate'),
  (NULL, 'Lat pulldown',                 'strength', 'pull',  'compound',  false, 'weight_reps',   'beginner'),
  (NULL, 'Dumbbell biceps curl',         'strength', 'pull',  'isolation', false, 'weight_reps',   'beginner'),
  (NULL, 'Leg press',                    'strength', 'squat', 'compound',  false, 'weight_reps',   'beginner'),
  (NULL, 'Lying leg curl',               'strength', 'hinge', 'isolation', false, 'weight_reps',   'beginner'),
  (NULL, 'Standing calf raise',          'strength', 'other', 'isolation', false, 'weight_reps',   'beginner'),
  (NULL, 'Plank',                        'strength', 'core',  'isolation', false, 'time',          'beginner'),
  (NULL, 'Treadmill run',                'cardio',   'other', NULL,        false, 'distance_time', 'beginner');

INSERT INTO exercise_muscles (exercise_id, muscle_id, role, gym_id)
SELECT e.id, m.id, v.role::muscle_role, NULL
FROM (VALUES
  ('Barbell bench press', 'chest', 'primary'), ('Barbell bench press', 'front_delts', 'secondary'), ('Barbell bench press', 'triceps', 'secondary'),
  ('Incline dumbbell press', 'chest', 'primary'), ('Incline dumbbell press', 'front_delts', 'secondary'), ('Incline dumbbell press', 'triceps', 'secondary'),
  ('Seated dumbbell shoulder press', 'front_delts', 'primary'), ('Seated dumbbell shoulder press', 'side_delts', 'secondary'), ('Seated dumbbell shoulder press', 'triceps', 'secondary'),
  ('Cable lateral raise', 'side_delts', 'primary'),
  ('Triceps pushdown', 'triceps', 'primary'),
  ('Barbell back squat', 'quadriceps', 'primary'), ('Barbell back squat', 'glutes', 'secondary'), ('Barbell back squat', 'adductors', 'secondary'), ('Barbell back squat', 'lower_back', 'secondary'),
  ('Romanian deadlift', 'hamstrings', 'primary'), ('Romanian deadlift', 'glutes', 'primary'), ('Romanian deadlift', 'lower_back', 'secondary'),
  ('Barbell row', 'lats', 'primary'), ('Barbell row', 'upper_back', 'primary'), ('Barbell row', 'biceps', 'secondary'), ('Barbell row', 'rear_delts', 'secondary'), ('Barbell row', 'lower_back', 'secondary'),
  ('Pull-up', 'lats', 'primary'), ('Pull-up', 'biceps', 'secondary'), ('Pull-up', 'upper_back', 'secondary'),
  ('Lat pulldown', 'lats', 'primary'), ('Lat pulldown', 'biceps', 'secondary'),
  ('Dumbbell biceps curl', 'biceps', 'primary'), ('Dumbbell biceps curl', 'forearms', 'secondary'),
  ('Leg press', 'quadriceps', 'primary'), ('Leg press', 'glutes', 'secondary'),
  ('Lying leg curl', 'hamstrings', 'primary'),
  ('Standing calf raise', 'calves', 'primary'),
  ('Plank', 'abs', 'primary'), ('Plank', 'obliques', 'secondary')
) AS v(ex, mu, role)
JOIN exercises e ON e.name = v.ex AND e.gym_id IS NULL
JOIN muscles m   ON m.code = v.mu;

INSERT INTO exercise_equipment (exercise_id, equipment_id, gym_id)
SELECT e.id, q.id, NULL
FROM (VALUES
  ('Barbell bench press', 'barbell'), ('Barbell bench press', 'bench'),
  ('Incline dumbbell press', 'dumbbell'), ('Incline dumbbell press', 'bench'),
  ('Seated dumbbell shoulder press', 'dumbbell'), ('Seated dumbbell shoulder press', 'bench'),
  ('Cable lateral raise', 'cable'), ('Triceps pushdown', 'cable'),
  ('Barbell back squat', 'barbell'), ('Romanian deadlift', 'barbell'), ('Barbell row', 'barbell'),
  ('Pull-up', 'pull_up_bar'), ('Pull-up', 'bodyweight'), ('Lat pulldown', 'cable'),
  ('Dumbbell biceps curl', 'dumbbell'), ('Leg press', 'machine'), ('Lying leg curl', 'machine'),
  ('Standing calf raise', 'machine'), ('Plank', 'bodyweight'), ('Treadmill run', 'machine')
) AS v(ex, eq)
JOIN exercises e ON e.name = v.ex AND e.gym_id IS NULL
JOIN equipment q ON q.code = v.eq;

-- Starter contraindication flags: conservative defaults for the coach to review, not medical advice
INSERT INTO exercise_contraindications (exercise_id, body_region, note, gym_id)
SELECT e.id, v.region::body_region, 'Starter flag: coach to review', NULL
FROM (VALUES
  ('Barbell bench press', 'shoulder'), ('Incline dumbbell press', 'shoulder'),
  ('Seated dumbbell shoulder press', 'shoulder'), ('Barbell back squat', 'knee'),
  ('Barbell back squat', 'lower_back'), ('Romanian deadlift', 'lower_back'),
  ('Barbell row', 'lower_back'), ('Leg press', 'knee'), ('Pull-up', 'shoulder'),
  ('Pull-up', 'elbow'), ('Treadmill run', 'knee'), ('Treadmill run', 'ankle')
) AS v(ex, region)
JOIN exercises e ON e.name = v.ex AND e.gym_id IS NULL;

-- Starter rules (thresholds are defaults, editable per gym)
INSERT INTO rules (gym_id, code, name, severity, applies_to, condition, action, cooldown_days) VALUES
  (NULL, 'cut_stalled', 'Cut stalled', 'suggestion',
   '{"goal_type":"cut"}',
   '{"all":[{"metric":"weekly_weight_change_pct","weeks":2,"op":">","value":-0.3},{"metric":"nutrition_on_target_ratio","window_days":14,"op":">=","value":0.8}]}',
   '{"type":"adjust_calories","kcal_delta":-150,"alternative":"add_cardio_session","needs_approval":true}', 14),
  (NULL, 'cut_too_fast', 'Cut too fast', 'suggestion',
   '{"goal_type":"cut"}',
   '{"all":[{"metric":"weekly_weight_change_pct","weeks":2,"op":"<","value":-1.0}]}',
   '{"type":"adjust_calories","kcal_delta":150,"needs_approval":true}', 14),
  (NULL, 'bulk_too_fast', 'Bulk too fast', 'suggestion',
   '{"goal_type":"bulk"}',
   '{"all":[{"metric":"weekly_weight_change_pct","weeks":3,"op":">","value":0.5}]}',
   '{"type":"adjust_calories","kcal_delta":-150,"needs_approval":true}', 14),
  (NULL, 'lift_plateau', 'Lift plateau', 'suggestion',
   '{}',
   '{"all":[{"metric":"e1rm_change_kg_main_lift","weeks":3,"op":"<=","value":0},{"metric":"workout_adherence_ratio","window_days":28,"op":">=","value":0.9}]}',
   '{"type":"coach_review","options":["review_sleep_and_food","add_one_set","schedule_deload"],"needs_approval":true}', 21),
  (NULL, 'deload_due', 'Deload due', 'suggestion',
   '{}',
   '{"any":[{"metric":"consecutive_training_weeks","op":">=","value":6},{"all":[{"metric":"session_rpe_trend","weeks":2,"op":">","value":0},{"metric":"reps_trend","weeks":2,"op":"<","value":0}]}]}',
   '{"type":"schedule_deload","volume_factor":0.5,"needs_approval":true}', 28),
  (NULL, 'low_protein', 'Low protein', 'info',
   '{}',
   '{"all":[{"metric":"days_protein_below_90pct","window_days":7,"op":">=","value":4}]}',
   '{"type":"message_client","template":"protein_tips"}', 7),
  (NULL, 'missed_checkin', 'Missed check-in', 'info',
   '{}',
   '{"all":[{"metric":"days_since_weigh_in","op":">=","value":14}]}',
   '{"type":"remind_client","notify_coach":true}', 7),
  (NULL, 'low_attendance', 'Low attendance', 'suggestion',
   '{}',
   '{"all":[{"metric":"workout_adherence_ratio","window_days":28,"op":"<","value":0.6}]}',
   '{"type":"create_coach_task","task":"outreach"}', 14),
  (NULL, 'muscle_loss_risk', 'Muscle loss risk', 'suggestion',
   '{"goal_type":"cut"}',
   '{"all":[{"metric":"fat_mass_share_of_weight_lost","op":"<","value":0.5}]}',
   '{"type":"coach_review","options":["ease_deficit","review_protein","review_volume"],"needs_approval":true}', 21),
  (NULL, 'aggressive_goal', 'Aggressive goal', 'info',
   '{}',
   '{"all":[{"metric":"required_weekly_change_pct_abs","op":">","value":1.0}]}',
   '{"type":"warn_coach_on_save"}', 0),
  (NULL, 'new_injury', 'New injury', 'info',
   '{}',
   '{"all":[{"metric":"injury_logged","op":"=","value":true}]}',
   '{"type":"hide_contraindicated_exercises","notify_coach":true}', 0),
  (NULL, 'safety_flag', 'Safety flag', 'safety',
   '{}',
   '{"any":[{"all":[{"metric":"par_q_any_yes","op":"=","value":true},{"metric":"clearance_recorded","op":"=","value":false}]},{"metric":"resting_hr_or_bp_outside_gym_limits","op":"=","value":true}]}',
   '{"type":"block_program_start","until":"coach_records_clearance"}', 0);

-- =====================================================================
-- updated_at triggers on every table that has the column
-- =====================================================================
DO $$
DECLARE t text;
BEGIN
  FOR t IN
    SELECT c.table_name
    FROM information_schema.columns c
    JOIN information_schema.tables tb
      ON tb.table_schema = c.table_schema AND tb.table_name = c.table_name AND tb.table_type = 'BASE TABLE'
    WHERE c.table_schema = 'public' AND c.column_name = 'updated_at'
  LOOP
    EXECUTE format('CREATE TRIGGER %I BEFORE UPDATE ON %I FOR EACH ROW EXECUTE FUNCTION set_updated_at()',
                   t || '_set_updated_at', t);
  END LOOP;
END $$;

-- =====================================================================
-- Row-level security: tenant isolation
-- The application connects as a non-owner role and runs, per request:
--     SELECT set_config('app.current_gym_id', '<gym uuid>', true);
-- Platform staff use a separate role with BYPASSRLS and write to audit_log.
-- =====================================================================
DO $$
DECLARE t text;
BEGIN
  FOR t IN
    SELECT c.table_name
    FROM information_schema.columns c
    JOIN information_schema.tables tb
      ON tb.table_schema = c.table_schema AND tb.table_name = c.table_name AND tb.table_type = 'BASE TABLE'
    WHERE c.table_schema = 'public' AND c.column_name = 'gym_id'
  LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
    EXECUTE format(
      'CREATE POLICY tenant_isolation ON %I USING (gym_id IS NULL OR gym_id = app_gym_id()) WITH CHECK (gym_id = app_gym_id())',
      t);
  END LOOP;
END $$;

-- gyms are keyed by id; users are visible only through a membership in the current gym
ALTER TABLE gyms ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON gyms USING (id = app_gym_id()) WITH CHECK (id = app_gym_id());

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON users
  USING (EXISTS (SELECT 1 FROM gym_memberships gm WHERE gm.user_id = users.id AND gm.gym_id = app_gym_id()));

COMMIT;
