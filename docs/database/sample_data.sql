-- =====================================================================
-- Sample data: the worked example from the design doc
-- One gym, three people, one client with 4 weekly check-ins, a cut goal,
-- a nutrition plan, one Push A session, two food entries and a pending
-- "cut stalled" recommendation. Load after schema.sql. Fictional people.
-- =====================================================================
BEGIN;

INSERT INTO gyms (id, name, slug, timezone, country_code)
VALUES ('10000000-0000-0000-0000-000000000001', 'Iron Works Gym', 'iron-works', 'America/Los_Angeles', 'US');

INSERT INTO users (id, email, full_name, preferred_name) VALUES
  ('20000000-0000-0000-0000-000000000001', 'ana.admin@example.com',  'Ana Admin',    'Ana'),
  ('20000000-0000-0000-0000-000000000002', 'tom.trainer@example.com', 'Tom Trainer',  'Tom'),
  ('20000000-0000-0000-0000-000000000003', 'chris.client@example.com', 'Chris Client', 'Chris');

INSERT INTO gym_memberships (id, gym_id, user_id, role) VALUES
  ('30000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000001', 'gym_admin'),
  ('30000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000002', 'trainer'),
  ('30000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', '20000000-0000-0000-0000-000000000003', 'client');

INSERT INTO client_profiles
  (id, gym_id, membership_id, date_of_birth, sex_for_formulas, height_cm, training_experience, days_per_week, equipment_access, activity_level)
VALUES
  ('40000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', '30000000-0000-0000-0000-000000000003',
   '1994-03-18', 'male', 178.0, 'intermediate', 4, 'full_gym', 'moderate');

INSERT INTO client_staff_assignments (gym_id, client_id, staff_membership_id, assignment_role, starts_on)
VALUES ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001',
        '30000000-0000-0000-0000-000000000002', 'trainer', '2026-09-01');

INSERT INTO health_screenings (gym_id, client_id, answers, any_yes, signed_at, signed_name)
VALUES ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001',
        '{"q1":false,"q2":false,"q3":false,"q4":false,"q5":false,"q6":false,"q7":false}', false,
        '2026-09-01 10:00-07', 'Chris Client');

-- Four weekly check-ins (client is 178 cm; body fat from the Navy formula)
INSERT INTO body_checkins (id, gym_id, client_id, checkin_date, measured_at, measured_by, context, weight_kg, body_fat_pct, body_fat_method)
VALUES
  ('50000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-09-07', '2026-09-07 07:30-07', '30000000-0000-0000-0000-000000000002', 'morning, fasted', 86.20, 19.9, 'navy_tape'),
  ('50000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-09-14', '2026-09-14 07:30-07', '30000000-0000-0000-0000-000000000002', 'morning, fasted', 85.60, 19.4, 'navy_tape'),
  ('50000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-09-21', '2026-09-21 07:30-07', '30000000-0000-0000-0000-000000000002', 'morning, fasted', 85.10, 18.8, 'navy_tape'),
  ('50000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-09-28', '2026-09-28 07:30-07', '30000000-0000-0000-0000-000000000002', 'morning, fasted', 84.70, 18.5, 'navy_tape');

INSERT INTO circumference_readings (checkin_id, gym_id, site, value_cm) VALUES
  ('50000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'waist', 90.5),
  ('50000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', 'neck',  39.0),
  ('50000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'waist', 89.8),
  ('50000000-0000-0000-0000-000000000002', '10000000-0000-0000-0000-000000000001', 'neck',  39.0),
  ('50000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', 'waist', 89.2),
  ('50000000-0000-0000-0000-000000000003', '10000000-0000-0000-0000-000000000001', 'neck',  39.2),
  ('50000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 'waist', 88.6),
  ('50000000-0000-0000-0000-000000000004', '10000000-0000-0000-0000-000000000001', 'neck',  39.0);

INSERT INTO calculated_metrics (gym_id, client_id, checkin_id, metric_code, value, unit, formula_code, formula_version, inputs)
VALUES ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '50000000-0000-0000-0000-000000000004',
        'body_fat_pct', 18.5, 'percent', 'navy_male', 1, '{"height_cm":178,"waist_cm":88.6,"neck_cm":39.0}');

-- Goal: a cut
INSERT INTO client_goals
  (gym_id, client_id, goal_type, start_date, target_date, start_weight_kg, start_body_fat_pct, target_body_fat_pct,
   training_style_id, nutrition_phase, cardio_sessions_per_week, set_by)
SELECT '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', 'cut',
       '2026-12-14', '2027-03-01', 84.70, 18.5, 12.0, ts.id, 'cut', 2, '30000000-0000-0000-0000-000000000002'
FROM training_styles ts WHERE ts.code = 'hypertrophy' AND ts.gym_id IS NULL;

-- Nutrition plan: 2,797 kcal need x 0.80 = 2,238 kcal
INSERT INTO nutrition_plans
  (id, gym_id, client_id, phase, diet_pattern, kcal_target, protein_g, fat_g, carb_g, meals_per_day,
   bmr_method, bmr_kcal, activity_multiplier, start_date, created_by)
VALUES
  ('60000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001',
   'cut', 'high_protein', 2238, 159.0, 62.0, 261.0, 4, 'mifflin_st_jeor', 1804, 1.550, '2026-12-14',
   '30000000-0000-0000-0000-000000000002');

-- Program: Push A
INSERT INTO programs (id, gym_id, client_id, name, goal_type, training_style_id, weeks, status, start_date, created_by)
SELECT '70000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001',
       'Cut block 1', 'cut', ts.id, 8, 'active', '2026-12-14', '30000000-0000-0000-0000-000000000002'
FROM training_styles ts WHERE ts.code = 'hypertrophy' AND ts.gym_id IS NULL;

INSERT INTO program_days (id, gym_id, program_id, week_no, day_no, label)
VALUES ('71000000-0000-0000-0000-000000000001', '10000000-0000-0000-0000-000000000001',
        '70000000-0000-0000-0000-000000000001', 1, 1, 'Push A');

INSERT INTO program_day_exercises (gym_id, program_day_id, exercise_id, position, sets, rep_min, rep_max, target_rir, rest_sec)
SELECT '10000000-0000-0000-0000-000000000001', '71000000-0000-0000-0000-000000000001', e.id, v.pos, v.sets, v.rmin, v.rmax, v.rir, v.rest
FROM (VALUES
  (1, 'Barbell bench press',           4, 6, 10, 2.0, 120),
  (2, 'Incline dumbbell press',        3, 8, 12, 2.0,  90),
  (3, 'Seated dumbbell shoulder press',3, 8, 12, 2.0,  90),
  (4, 'Cable lateral raise',           3, 12, 15, 1.0,  60),
  (5, 'Triceps pushdown',              3, 10, 15, 1.0,  60)
) AS v(pos, ex, sets, rmin, rmax, rir, rest)
JOIN exercises e ON e.name = v.ex AND e.gym_id IS NULL;

-- One logged Push A session (bench press only)
INSERT INTO workout_sessions (id, gym_id, client_id, program_day_id, started_at, ended_at, session_rpe)
VALUES ('80000000-0000-0000-0000-000000000451', '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001',
        '71000000-0000-0000-0000-000000000001', '2026-12-15 17:30-08', '2026-12-15 18:25-08', 8.0);

INSERT INTO set_logs (gym_id, session_id, exercise_id, set_number, weight_kg, reps, rpe, is_warmup)
SELECT '10000000-0000-0000-0000-000000000001', '80000000-0000-0000-0000-000000000451', e.id, v.n, v.w, v.r, v.rpe, v.warm
FROM (VALUES
  (1, 40.0, 10, NULL::numeric, true),
  (2, 80.0,  8, 8.0,           false),
  (3, 80.0,  8, 8.5,           false),
  (4, 80.0,  7, 9.0,           false)
) AS v(n, w, r, rpe, warm)
JOIN exercises e ON e.name = 'Barbell bench press' AND e.gym_id IS NULL;

-- Two food entries (rounded, illustrative nutrient values)
INSERT INTO food_log_entries (gym_id, client_id, logged_at, meal_type, description, quantity_g, kcal, protein_g, fat_g, carb_g)
VALUES
  ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-12-14 12:40-08', 'lunch', 'Chicken breast cooked', 150, 248, 46.5, 5.4, 0.0),
  ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-12-14 12:40-08', 'lunch', 'White rice cooked',     200, 260,  5.4, 0.6, 56.0);

-- Three weekly summaries and the resulting pending recommendation
INSERT INTO weekly_client_summaries (gym_id, client_id, week_start, avg_weight_kg, weight_change_pct, nutrition_days_logged, nutrition_days_on_target)
VALUES
  ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-12-14', 84.70, NULL,  7, 6),
  ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-12-21', 84.63, -0.08, 7, 6),
  ('10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', '2026-12-28', 84.56, -0.08, 7, 6);

INSERT INTO recommendations (gym_id, client_id, rule_id, severity, message, suggested_change, inputs)
SELECT '10000000-0000-0000-0000-000000000001', '40000000-0000-0000-0000-000000000001', r.id, r.severity,
       'Weight has been flat for two weeks while you followed the plan.',
       '{"kcal_from":2238,"kcal_to":2088,"carb_g_from":261,"carb_g_to":223,"alternative":"add one 30-minute cardio session"}',
       '{"weekly_avg_weights_kg":[84.70,84.63,84.56],"weekly_changes_pct":[-0.08,-0.08],"nutrition_on_target_ratio":0.86,"bmr_floor_kcal":1804}'
FROM rules r WHERE r.code = 'cut_stalled' AND r.gym_id IS NULL;

COMMIT;
