# Data Model: Gym Instructor Platform

Source of truth: `docs/database/schema.sql` (47 tables, 36 enum types). This file maps spec entities to tables and records rules; it does not repeat columns. Units are metric. Primary keys are UUIDs created by clients when offline. Every gym-owned table carries `gym_id` and RLS.

## Entities by context

| Context | Entity (spec) | Tables | Key rules |
|---|---|---|---|
| identity | Gym, User, Membership | `gyms`, `users`, `platform_admins`, `gym_memberships` | Role lives on membership; unique member per gym (409); gym soft-deleted |
| client | Client | `client_profiles` | Height 100 to 250 cm; membership must be a client; one profile per membership |
| client | Staff Assignment | `client_staff_assignments` | Staff roles only; ending sets end date, history kept |
| client | Screening, Clearance | `health_screenings` | Full answers stored; any "yes" sets clearance required; clearance once (409); blocks programs and sessions |
| client | Injury, Restriction | `client_injuries`, `client_restrictions`, `exercise_contraindications` | Body region from enum; restrictions are a hard food filter |
| progress | Check-in | `body_checkins`, `circumference_readings`, `skinfold_readings`, `calculated_metrics` | Append-only; weight 20 to 400 kg; body fat 2 to 70% with a method; same client id twice gives 409 |
| progress | Photo | `progress_photos` | Private by default; angle enum; signed links only |
| progress | Weekly summary | `weekly_client_summaries` | Derived; missing week shows dash |
| goal | Goal, Template, Style | `client_goals`, `goal_templates`, `training_styles` | One active goal; loss over 1%/week needs sign-off; reps_min <= reps_max |
| training | Exercise | `exercises`, `exercise_muscles`, `exercise_equipment`, `muscles`, `equipment` | Platform rows (gym_id null) read-only; clone to edit; primary muscle required |
| training | Program | `programs`, `program_days`, `program_day_exercises` | Days replaced as a whole; defaults 3 x 8-12 @ 2 RIR |
| training | Session, Set | `workout_sessions`, `set_logs` | Idempotent by client UUID; warm-up excluded from volume and 1RM; RPE 1 to 10 |
| nutrition | Plan | `nutrition_plans`, `activity_levels` | New plan closes previous; target at or above BMR |
| nutrition | Meal plan | `meal_plan_days`, `meal_plan_meals`, `meal_plan_items`, `meal_templates`, `meal_template_items` | Replaced atomically; templates copied on use |
| nutrition | Food, Log | `foods`, `food_servings`, `food_log_entries` | Entry keeps nutrient snapshot; quantity > 0 |
| nutrition | Supplement | `supplements`, `client_supplements` | Dose and unit required; stop sets end date |
| rules | Rule, Evaluation, Recommendation | `rules`, `rule_evaluations`, `recommendations` | Platform rules read-only; cooldown 14 days; decide once (409) |
| compliance | Consent, Request, Audit | `consents`, `data_requests`, `audit_log` | Consents and audit append-only; erasure removes client-owned rows by key |

## State transitions

- **Membership**: invited, active, inactive.
- **Screening**: submitted, clearance required, cleared.
- **Goal**: active, achieved, abandoned.
- **Nutrition plan**: open, closed (when replaced).
- **Recommendation**: pending, approved, edited, dismissed (once).
- **Data request**: received, in progress, completed, rejected.
- **Injury**: active, recovering, resolved.

## Additions from analysis

| Context | Entity | Notes |
|---|---|---|
| compliance | Notification | New table `notifications` (gym_id, user_id, kind, payload reference, read_at) written by domain events; push delivery through `Notifier` |
| compliance | Data export | New `data_exports` (request_id, storage key, expires_at) linked to `data_requests`; archive built asynchronously |
| compliance | Device token | New `device_tokens` (user_id, platform, token) for push |

These need new Flyway migrations after `V1__schema.sql`; update `docs/database/schema.sql` first (constitution, source-of-truth rule).
