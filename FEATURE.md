# Gym Instructor Platform: User Stories

Sources: design boards in `docs/UX-UI/project/`, API contract in `docs/swagger/openapi.yaml`,
domain research in `docs/research/design-research.md`.

## How to read this document

Each story has: **Title**, **Description** (As a / I want / so that), **Screens** (design
boards), **Endpoints**, **Backend responses** and **Acceptance criteria** (Given / When / Then).

Roles (from the research): `platform_admin`, `gym_admin`, `trainer`, `nutritionist`, `client`.
Paths below omit the `/gyms/{gym_id}` prefix unless noted.

### Common backend responses (apply to every endpoint)

| Code | Meaning | When |
| --- | --- | --- |
| 200 / 201 / 204 | Success / created / deleted with no body | Normal outcomes |
| 400 | Bad request | Malformed JSON, bad query or path parameter |
| 401 | Unauthorized | Missing, expired or invalid token |
| 403 | Forbidden | Role or gym scope does not allow the action |
| 404 | Not found | Resource missing, deleted, or in another gym (never reveal other gyms) |
| 409 | Conflict | Duplicate or state conflict |
| 422 | Unprocessable | Valid JSON that breaks a business or validation rule |
| 429 | Too many requests | Rate limit hit; client retries after the `Retry-After` header |
| 500 | Internal server error | Unexpected failure; returns a generic error body with a trace id, no internals |

The OpenAPI file lists 200/201/204, 400, 401, 403, 404, 409, 422 and 429 per endpoint. 500 is
not in the contract today; every story below includes it as a behavior the backend MUST honor,
and the contract SHOULD be amended to document it.

### Cross-cutting acceptance criteria (every story)

- Every request is authenticated and scoped to one gym; data from another gym is never
  returned (a cross-gym id returns 404).
- Every screen shows loading, empty, error and success states (constitution VIII).
- A 500 or network failure shows a plain message with a Retry action and never loses what the
  user typed.
- A 429 shows "Too many requests, try again in a moment" and retries automatically after the
  wait.

---

## Epic 1. Identity and access

### US-01 View and update my profile
**Description**
As a signed-in user (any role)
I want to see and edit my profile and display units
so that the app shows my name and measurements the way I prefer.

**Screens:** profile and settings area of all clients. **Endpoints:** `GET /me`, `PATCH /me`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| GET /me | 200 user with memberships | 401, 403, 429, 500 |
| PATCH /me | 200 updated user | 400, 401, 403, 422, 429, 500 |

**Acceptance criteria**
- Given a valid token, when I open the app, then `GET /me` returns 200 and my name and roles
  per gym are shown.
- Given an expired token, when any call is made, then the API returns 401 and I am sent to sign in.
- Given I switch display units to imperial, when I save, then `PATCH /me` returns 200 and
  weights show in lb while stored values stay metric.
- Given an invalid value (for example an unknown unit), when I save, then the API returns 422
  and the field shows an error message.

### US-02 Create and manage a gym (tenant)
**Description**
As a platform admin
I want to create, update and delete gyms
so that each gym is an isolated tenant I can onboard and support.

**Endpoints:** `GET/POST /gyms`, `GET/PATCH/DELETE /gyms/{gym_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| GET /gyms | 200 list | 400, 401, 403, 429, 500 |
| POST /gyms | 201 gym | 400, 401, 403, 409 duplicate, 422, 429, 500 |
| GET /gyms/{gym_id} | 200 | 401, 403, 404, 429, 500 |
| PATCH /gyms/{gym_id} | 200 | 400, 401, 403, 404, 422, 429, 500 |
| DELETE /gyms/{gym_id} | 204 (soft delete) | 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given I am a platform admin, when I create a gym with a unique name, then the API returns 201
  and the gym appears in the list.
- Given a gym with the same unique key exists, when I create it, then the API returns 409.
- Given I am a gym admin, when I try to create or delete a gym, then the API returns 403.
- Given I delete a gym, then it is soft-deleted (204), no longer listed, and `GET` returns 404.
- Given a gym admin updates only their own gym (for example default units), then 200; another
  gym returns 404.

### US-03 Invite and manage staff members
**Description**
As a gym admin
I want to invite trainers, nutritionists and other admins and change their role or status
so that the right people can work with the right clients.

**Screens:** web "Gym settings". **Endpoints:** `GET/POST /members`,
`GET/PATCH /members/{membership_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| GET /members | 200 paged list | 400, 401, 403, 404, 429, 500 |
| POST /members | 201 invitation | 400, 401, 403, 404, 409 already a member, 422, 429, 500 |
| GET /members/{id} | 200 | 401, 403, 404, 429, 500 |
| PATCH /members/{id} | 200 | 400, 401, 403, 404, 422, 429, 500 |

**Acceptance criteria**
- Given I am a gym admin, when I invite an email with the role trainer, then 201 is returned and
  the member shows as "invited".
- Given the email already has a membership in this gym, when I invite again, then 409 is
  returned with a message to edit the existing member.
- Given a person is a trainer here and a client in another gym, then both memberships exist
  independently (roles live on the membership).
- Given I am a trainer, when I try to invite or change a role, then 403 is returned.
- Given I deactivate a member, then 200 is returned and that person can no longer reach the
  gym's data.
- Given an invalid role value, then 422 is returned.

---

## Epic 2. Clients, health and safety

### US-04 See my clients ordered by what needs attention (coach dashboard)
**Description**
As a trainer
I want a dashboard listing my clients with status, weight trend and last check-in, sorted by
what needs attention first
so that I act on safety flags, stalled plans and overdue check-ins before anything else.

**Screens:** `web-dashboard.dc.html` (summary tiles, weekly completion chart, clients table,
"Needs your review", "Check-ins due"). **Endpoints:** `GET /clients`,
`GET /clients/{client_id}/progress/weekly-summaries`, `GET /recommendations`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| GET /clients | 200 paged, filterable | 400 bad filter, 401, 403, 404, 429, 500 |
| GET /recommendations | 200 inbox | 400, 401, 403, 404, 429, 500 |
| GET .../weekly-summaries | 200 | 400, 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given I am a trainer, when I open the dashboard, then I see only my assigned clients (an admin
  sees the whole gym).
- Then the tiles show: active clients, need your review (with safety flag count), check-ins
  overdue (with client name and days), on track, and 7-day adherence.
- Then each client row shows goal and week, weight trend per week, last check-in and a status
  chip: On track, Stalled, Losing too fast, Check-in overdue, Clearance needed, Not started.
- Then rows sort safety first, then recommendations, then overdue check-ins, then on track.
- Given a safety flag exists, then it is visible on load without any interaction and cannot be
  dismissed from the dashboard (only by recording clearance).
- Given I have no clients, then an empty state offers "Add client".
- Given the API returns 500, then an inline error with Retry appears and the tiles do not show
  stale numbers.

### US-05 Create and edit a client
**Description**
As a gym admin or trainer
I want to create a client with profile data (birth date, sex used for calculations, height,
experience, days per week, equipment, activity level)
so that formulas, programs and exercise filters work from day one.

**Endpoints:** `GET/POST /clients`, `GET/PATCH/DELETE /clients/{client_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST /clients | 201 | 400, 401, 403, 404, 409 membership already a client, 422, 429, 500 |
| GET /clients/{id} | 200 | 401, 403, 404, 429, 500 |
| PATCH /clients/{id} | 200 | 400, 401, 403, 404, 422, 429, 500 |
| DELETE /clients/{id} | 204 soft delete | 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given valid data, when I create a client, then 201 is returned and the client appears in the list.
- Given height outside 100 to 250 cm, then 422 is returned naming the field.
- Given the membership is not a client membership (a trainer or admin), then 422 is returned.
- Given the client already has a profile, then 409 is returned.
- Given I am a trainer not assigned to this client, when I open it, then 403 (or 404 if outside
  my scope) is returned.
- Given I delete a client, then 204 is returned and a staff read writes an audit log row.
- Sex used for calculations is labeled "sex used for calculations", separate from gender.

### US-06 Assign a trainer or nutritionist to a client
**Description**
As a gym admin
I want to assign and end trainer and nutritionist assignments for a client
so that staff see only the clients they are responsible for.

**Endpoints:** `GET/POST /clients/{client_id}/staff`, `PATCH .../staff/{assignment_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| GET | 200 | 400, 401, 403, 404, 429, 500 |
| POST | 201 | 400, 401, 403, 404, 422 (not a staff role), 429, 500 |
| PATCH | 200 (assignment ended, history kept) | 400, 401, 403, 404, 422, 429, 500 |

**Acceptance criteria**
- Given a trainer membership, when I assign them to a client, then 201 and the trainer sees the
  client on their dashboard.
- Given I assign a client membership as staff, then 422 is returned.
- Given I end an assignment, then 200 is returned, the end date is set, and the history stays
  visible.
- Given a trainer, when they try to assign staff, then 403.

### US-07 Complete a health screening (PAR-Q+)
**Description**
As a client (or a trainer on their behalf)
I want to submit my PAR-Q+ answers and signature date
so that the gym knows whether I need a doctor's clearance before training.

**Screens:** referenced by `web-dashboard` ("Clearance needed") and `web-client` (health notes).
**Endpoints:** `GET/POST /clients/{client_id}/screenings`, `GET .../screenings/{screening_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST | 201 screening with `clearance_required` | 400, 401, 403, 404, 422 (missing answers or signature), 429, 500 |
| GET (list / one) | 200 | 400, 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given all answers are "no", when I submit, then 201 is returned and no clearance is required.
- Given any answer is "yes", then the screening is saved with the full answers (never only a
  pass or fail) and flagged as needing clearance.
- Given the signature date is missing, then 422 is returned.
- Given I am a client, then I can only read and submit my own screening; another client's
  returns 404.
- Given a flagged screening, then the dashboard shows "Clearance needed" for that client.

### US-08 Record medical clearance
**Description**
As a trainer or gym admin
I want to record that a client has medical clearance
so that a flagged client can start their program.

**Screens:** `web-dashboard` "Safety" card with "Request clearance". **Endpoint:**
`POST /clients/{client_id}/screenings/{screening_id}/clearance`.

**Backend responses:** 200 cleared; 400, 401, 403, 404; **409** already cleared; **422** missing
clearance details (who cleared, date); 429; 500.

**Acceptance criteria**
- Given a flagged screening, when I record clearance with the clearing professional and date,
  then 200 is returned and the safety flag disappears.
- Given the screening is already cleared, then 409 is returned.
- Given a client is flagged and not cleared, then starting a program or session is blocked until
  clearance is recorded.
- Given a nutritionist or client calls this, then 403.
- Clearance is written to the audit log.

### US-09 Record and track injuries
**Description**
As a trainer or client
I want to record an injury with body part, side and status
so that exercises that load it are hidden or warned about.

**Screens:** `web-client` health notes ("Left shoulder impingement, avoid overhead load");
`web-program` exercise picker ("Avoid for Chris"). **Endpoints:** `GET/POST /clients/{client_id}/injuries`,
`PATCH .../injuries/{injury_id}`.

**Backend responses:** GET 200; POST 201; PATCH 200; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I record "left shoulder, recovering", then 201 is returned and the coach is notified.
- Given an injury is active, then the exercise library hides or flags exercises contraindicated
  for that body part for this client.
- Given I mark the injury resolved, then 200 and exercises are available again.
- Given an unknown body part, then 422.

### US-10 Manage allergies and dietary restrictions
**Description**
As a client or nutritionist
I want to add and remove allergies and dietary restrictions
so that food search and meal plans never suggest what I cannot eat.

**Endpoints:** `GET/POST /clients/{client_id}/restrictions`, `DELETE .../restrictions/{restriction_id}`.

**Backend responses:** GET 200; POST 201; DELETE 204; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I add "peanut allergy", then 201 is returned and foods containing peanut are excluded
  from suggestions (a hard filter, not a hint).
- Given I remove a restriction, then 204 and the filter is lifted.
- Given a restriction id from another client, then 404.

---

## Epic 3. Check-ins, photos and progress

### US-11 Record a check-in (weight, body fat, tape, vitals)
**Description**
As a client
I want to log my weight and, when due, my tape measurements and body fat
so that my progress and my coach's plan stay up to date.

**Screens:** `ios-progress` ("Check-in", "Log weight", "Measure again"). **Endpoints:**
`GET/POST /clients/{client_id}/check-ins`, `GET/DELETE .../check-ins/{checkin_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST | 201 check-in with calculated metrics | 400, 401, 403, 404, 409 duplicate, 422, 429, 500 |
| GET list / one | 200 | 400, 401, 403, 404, 429, 500 |
| DELETE | 204 soft delete | 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given a quick weigh-in with weight only, then 201 is returned.
- Given body fat is sent without a method (navy_tape, caliper, smart_scale, inbody, dexa), then
  422 is returned.
- Given a female client with Navy tape, then hip is required; for a male client, neck and waist
  suffice. Missing required sites return 422.
- Given weight is outside 20 to 400 kg or body fat outside 2 to 70%, then 422 (hard limit).
- Given weight changes more than 3 kg from the last weekly check-in, or body fat is under 5% or
  over 60%, then 201 is still returned with a warning to confirm (soft validation).
- Given a repeat submission with the same client-generated id, then 409 and no duplicate row.
- Given I save, then BMI, body fat, lean mass and the formula name and version are stored.
- Check-ins are append-only: a correction is a new row, and delete is a soft delete.

### US-12 Upload and review progress photos
**Description**
As a client
I want to upload front, side and back photos that stay private
so that I and my coach can compare visual progress.

**Endpoints:** `GET/POST /clients/{client_id}/photos`, `GET/DELETE .../photos/{photo_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST | 201 short-lived signed upload link | 400, 401, 403, 404, 422 (bad angle or type), 429, 500 |
| GET list / one | 200 with short-lived signed view link | 400, 401, 403, 404, 429, 500 |
| DELETE | 204 | 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given I request an upload for the angle "front", then 201 returns a signed link that expires
  quickly and the photo is private by default.
- Given an unknown angle, then 422.
- Given I am staff not assigned to the client, then 403/404 and nothing is returned.
- Given staff view a photo, then an audit log row is written.
- Given I delete a photo, then 204 and the image is no longer viewable.

### US-13 See my weight trend and goal progress (client)
**Description**
As a client
I want to see my weight, body fat and strength charts with my weekly change and distance to goal
so that I know if I am on track.

**Screens:** `ios-progress.dc.html` (Weight / Body fat / Strength tabs, "This week", "To goal",
latest measurements). **Endpoints:** `GET /clients/{client_id}/progress/weight-trend`,
`GET .../metrics`, `GET .../progress/e1rm`.

**Backend responses:** 200; errors 400 (bad date range), 401, 403, 404, 429, 500.

**Acceptance criteria**
- Given I have check-ins, then the chart shows the weekly average weight with the point where
  the cut started and the goal date.
- Then "This week" shows the change in kg and percent of body weight, and "To goal" shows kg
  remaining to the target.
- Given I have no check-ins, then an empty state with "Log weight" appears (no placeholder
  numbers).
- Given a body fat reading is old, then a "Measure again" action is shown next to it.
- Charts compare readings of the same body fat method only.
- Each number has a text equivalent for screen readers.

### US-14 Review a client's progress (coach)
**Description**
As a trainer
I want to see one client's weight, body fat and waist trend, weekly summary and latest
measurements
so that I can judge whether the plan is working.

**Screens:** `web-client.dc.html` (tabs Overview, Training, Nutrition, Check-ins, Notes; weight
trend; weekly summary table; goal card; latest measurements; health notes). **Endpoints:**
`GET /clients/{client_id}/progress/weight-trend`, `.../weekly-summaries`, `.../metrics`,
`GET /clients/{client_id}/goals`.

**Backend responses:** 200; errors 400, 401, 403, 404, 429, 500.

**Acceptance criteria**
- Then the weekly summary lists weight (weekly average), change, calories, protein and workouts
  completed of planned.
- Then the goal card shows kg to go, plan rate versus actual rate, and body fat from-to.
- Given the client is not assigned to me, then 403/404.
- Given no data for a week, then the row shows a dash, not zero.
- Each staff read writes an audit log row.

### US-15 See weekly hard sets and estimated 1RM
**Description**
As a trainer or client
I want to see weekly hard sets per muscle and estimated 1RM per lift
so that volume and strength progress are measurable.

**Endpoints:** `GET /clients/{client_id}/progress/weekly-muscle-sets`, `.../progress/e1rm`.

**Backend responses:** 200; errors 400, 401, 403, 404, 429, 500.

**Acceptance criteria**
- Warm-up sets are excluded; a secondary muscle counts as half a set.
- Given the sample session (3 working sets of bench press), then chest 3.0, front delts 1.5,
  triceps 1.5.
- Given 80 kg for 8 reps, then estimated 1RM is 101.3 kg (Epley) and the formula is returned.
- Given a set above 10 reps, then the estimate is flagged low confidence.

---

## Epic 4. Goals and training styles

### US-16 Set a client goal from a template
**Description**
As a trainer
I want to set a goal (strength, bulk, cut, recomp, endurance, power, general health) with start
and target values
so that training style, nutrition phase and cardio defaults are filled in and I can override them.

**Endpoints:** `GET/POST /clients/{client_id}/goals`, `GET/PATCH .../goals/{goal_id}`,
`GET/POST /goal-templates`, `PATCH /goal-templates/{template_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST goals | 201 | 400, 401, 403, 404, 409 active goal exists, 422, 429, 500 |
| PATCH goals | 200 (close as achieved or abandoned) | 400, 401, 403, 404, 422, 429, 500 |
| GET goals / one | 200 | 400, 401, 403, 404, 429, 500 |
| goal-templates | 200 / 201 / 200 | 400, 401, 403, 404, 422, 429, 500 |

**Acceptance criteria**
- Given a cut goal, when I save, then the defaults (hypertrophy, deficit, 2 cardio sessions) are
  prefilled and editable.
- Given the client already has an active goal, then 409 until the old one is closed.
- Given the goal needs more than 1% body weight loss per week (example: 84.7 kg to 78.4 kg by
  Mar 1 is 0.67%, which is fine), then a warning is shown and coach sign-off is required;
  otherwise 422.
- Given a goal is closed, then history is kept (status achieved or abandoned).

### US-17 Configure training styles
**Description**
As a gym admin
I want to copy and edit training style parameters (reps, % of 1RM, rest, weekly sets, RIR)
so that program defaults match my gym's method.

**Endpoints:** `GET/POST /training-styles`, `GET/PATCH /training-styles/{style_id}`.

**Backend responses:** 200 / 201 / 200; errors 400, 401, 403, 404, 409 duplicate code, 422, 429, 500.

**Acceptance criteria**
- Platform styles are read-only (editing returns 403); I can copy one into my gym and edit the copy.
- Given reps_min greater than reps_max, then 422.
- Given a duplicate code in my gym, then 409.

---

## Epic 5. Exercises, programs and workouts

### US-18 Browse the exercise library with injury filtering
**Description**
As a trainer
I want to search exercises by muscle, equipment and movement and hide those a client should avoid
so that I never prescribe an unsafe movement by accident.

**Screens:** `web-program` add-exercise panel (search, "Hide exercises Chris should avoid",
"Safe for Chris", "Add anyway"). **Endpoints:** `GET /exercises`, `GET /exercises/{id}`,
`GET /muscles`, `GET /equipment`.

**Backend responses:** 200; errors 400, 401, 403, 404, 429, 500.

**Acceptance criteria**
- Given a client with a shoulder injury, when the toggle "Hide exercises to avoid" is on, then
  overhead barbell presses are hidden; when off, they show "Avoid for Chris" with the reason.
- Given I add an avoided exercise anyway, then a confirmation names the reason and the choice
  is recorded.
- Given the client's equipment access is home_basic, then only compatible exercises appear.
- Given no results, then the empty state suggests clearing filters.

### US-19 Create, clone and retire exercises
**Description**
As a gym admin or trainer
I want to add my own exercises or clone a platform exercise and edit the copy
so that the library fits my gym.

**Endpoints:** `POST /exercises`, `PATCH /exercises/{id}`, `DELETE /exercises/{id}`,
`POST /exercises/{id}/clone`.

**Backend responses:** POST 201; PATCH 200; DELETE 204; clone 201; errors 400, 401, 403
(editing a platform exercise), 404, 409 duplicate name, 422, 429, 500.

**Acceptance criteria**
- Given a platform exercise, when I edit it directly, then 403; when I clone it, then 201 and
  the copy is editable.
- Given a missing primary muscle, then 422.
- Given I retire an exercise used in programs, then 204 and past logs stay intact.

### US-20 Build a program
**Description**
As a trainer
I want to create a program with workout days and exercise lines (sets, reps, RIR, rest) and see
weekly sets per muscle
so that the plan reaches the target volume.

**Screens:** `web-program.dc.html` (tabs Workouts, Weekly volume, Notes, Assigned clients;
"Sets per muscle each week" with 10 to 20 band; table Exercise, Sets, Reps, RIR, Rest). **Endpoints:**
`GET/POST /programs`, `GET/PATCH /programs/{id}`, `PUT /programs/{id}/days`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST /programs | 201 | 400, 401, 403, 404, 422, 429, 500 |
| GET /programs, /programs/{id} | 200 | 400, 401, 403, 404, 429, 500 |
| PATCH /programs/{id} | 200 | 400, 401, 403, 404, 422, 429, 500 |
| PUT /programs/{id}/days | 200 (replaces all days and lines) | 400, 401, 403, 404, 422, 429, 500 |

**Acceptance criteria**
- Given a new exercise is added, then it starts at 3 sets of 8 to 12 reps with 2 RIR.
- Then the weekly volume chart counts hard sets per muscle (primary 1, secondary 0.5) and marks
  muscles outside 10 to 20 as "low" or "high" without blocking the save.
- Given rep_min above rep_max or sets below 1, then 422 names the line.
- Given an exercise unknown to the gym, then 422.
- Given the program has an unsaved change, when I leave, then I am asked to save or discard.
- Given the request fails with 500, then my edits stay on screen and Save can be retried.

### US-21 Duplicate a template and assign a program to a client
**Description**
As a trainer
I want to clone a template or program for a client
so that I can adapt it without changing the template.

**Screens:** `web-program` ("Duplicate", "Assigned clients"). **Endpoint:** `POST /programs/{id}/clone`.

**Backend responses:** 201; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I clone a template for a client, then 201 and later edits to the copy never change the
  template.
- Given the client is flagged and not cleared, then assigning the program returns 422 with the
  clearance reason.
- Given a client in another gym, then 404.

### US-22 See today's plan (client)
**Description**
As a client
I want a Today screen with my planned workout, calories left, weight and workouts done
so that I know what to do now.

**Screens:** `ios-today.dc.html`, `android-today.dc.html` ("Planned workout Push A", "Start workout",
nutrition ring, weight, workouts 3 of 4, coach message). **Endpoints:** `GET /programs/{id}`,
`GET /clients/{client_id}/nutrition/days`, `GET .../progress/weight-trend`,
`GET .../workout-sessions`.

**Backend responses:** 200; errors 401, 403, 404 (no active program), 429, 500.

**Acceptance criteria**
- Then I see the next planned day (name, exercise count, time), "Start workout", kcal left with
  macros, latest weight, and workouts this week.
- Given no active program, then an empty state tells me my coach has not assigned one.
- Given a flagged and uncleared screening, then "Start workout" is replaced by a clear
  explanation and nothing can be started.
- Ring and numbers are shown together ("956 of 2,238 kcal").

### US-23 Log a workout (sets, rest timer, offline)
**Description**
As a client
I want to log each set (weight, reps, RPE) with previous results shown and a rest timer
so that my training is recorded with almost no typing.

**Screens:** `ios-workout.dc.html`, `android-workout.dc.html` (elapsed time, set table SET /
PREVIOUS / KG / REPS / RPE, "Add set", "Up next", rest -15 / +15 / Skip, "Finish").
**Endpoints:** `PUT /clients/{client_id}/workout-sessions/{session_id}`, `PUT .../sets/{set_id}`,
`PATCH .../sets/{set_id}`, `DELETE .../sets/{set_id}`, `GET .../workout-sessions/{session_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| PUT session | 201 created, 200 already exists (idempotent) | 400, 401, 403, 404, 422, 429, 500 |
| PUT set | 201 created, 200 replayed | 400, 401, 403, 404, 422, 429, 500 |
| PATCH / DELETE set | 200 / 204 | 400, 401, 403, 404, 422, 429, 500 |
| GET session | 200 with its sets | 401, 403, 404, 429, 500 |

**Acceptance criteria**
- Given the client-generated UUID for a set, when the phone retries after a network drop, then
  the second PUT returns 200 and no duplicate set exists.
- Given I am offline, then sets are kept on the device and synced when back online, in order.
- Given a warm-up row ("W"), then it is flagged and excluded from volume and 1RM.
- Given reps below 0 or an RPE outside 1 to 10, then 422 and the field shows the error.
- Given a set is logged, then the previous result for that exercise and set number is shown
  beside the inputs, with tabular figures.
- Given I finish a set, then the rest timer starts with the exercise's rest time, and -15, +15
  and Skip work.
- Given a session id from another client, then 404.
- Given an injured area, then exercises that load it show a warning before starting.

### US-24 Finish, edit or delete a session
**Description**
As a client
I want to finish a workout with a session RPE and notes, and fix mistakes later
so that my history is accurate.

**Endpoints:** `PATCH /clients/{client_id}/workout-sessions/{session_id}`,
`DELETE .../workout-sessions/{session_id}`, `GET .../workout-sessions`.

**Backend responses:** PATCH 200; DELETE 204; GET 200; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I tap Finish, then `ended_at` and session RPE are saved (200) and the summary shows
  volume load and estimated 1RM.
- Given a session with no working sets, then Finish asks to discard it instead.
- Given I delete a session, then 204, and weekly set counts and trends update.
- Given another client's session, then 404.

---

## Epic 6. Nutrition

### US-25 Calculate and start a nutrition plan
**Description**
As a trainer or nutritionist
I want calorie and macro targets calculated from the client's data and saved as a plan
so that the client has a clear daily target.

**Screens:** `ios-nutrition` ("Cut, 20% below TDEE", target 2,238 kcal, 159 / 261 / 62 g).
**Endpoints:** `POST /calculators/nutrition-targets`, `POST /calculators/bmr`,
`GET /activity-levels`, `GET/POST /clients/{client_id}/nutrition-plans`,
`GET .../nutrition-plans/current`, `GET/PATCH .../nutrition-plans/{plan_id}`.

**Backend responses**
| Endpoint | Success | Errors |
| --- | --- | --- |
| POST /calculators/* | 200 result with formula code and version | 400, 401, 403, 422, 429, 500 |
| POST nutrition-plans | 201 (closes the previous plan) | 400, 401, 403, 404, 409 open plan conflict, 422, 429, 500 |
| GET current / by id / list | 200 | 400, 401, 403, 404 (no plan), 429, 500 |
| PATCH plan | 200 | 400, 401, 403, 404, 422, 429, 500 |

**Acceptance criteria**
- Given a male client of 84.7 kg and TDEE 2,797 kcal in a cut with a 20% deficit, then the plan
  shows 2,238 kcal, protein 159 g, fat 62 g, carbs 261 g.
- Given a target below the client's BMR, then 422 (safety floor) and the reason is shown.
- Given a new plan, then the previous open plan is closed and kept in history.
- Given the client has no plan, then `current` returns 404 and the app shows an empty state.
- Each saved number keeps its formula name and version.

### US-26 Build a meal plan from templates
**Description**
As a nutritionist or trainer
I want to compose a meal plan with meals and foods, using reusable meal templates
so that the client knows what to eat on training and rest days.

**Endpoints:** `GET/PUT /clients/{client_id}/nutrition-plans/{plan_id}/meal-plan`,
`GET/POST /meal-templates`, `GET/PATCH/DELETE /meal-templates/{id}`.

**Backend responses:** GET 200; PUT 200; POST 201; DELETE 204; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given the client has a peanut allergy, then a food with peanut cannot be saved (422).
- Given the plan is replaced, then the whole plan is saved atomically (200) or not at all.
- Given the plan exceeds the calorie target by more than the gym tolerance, then a warning shows.
- Given a meal template is deleted, then plans that used it keep their own copy.

### US-27 Search, add and import foods
**Description**
As a client or nutritionist
I want to search foods, add a custom food and import from USDA
so that I can log what I really eat.

**Screens:** `ios-nutrition` "Add food". **Endpoints:** `GET /foods`, `POST /foods`,
`POST /foods/import-usda`, `GET/PATCH /foods/{food_id}`.

**Backend responses:** GET 200; POST 201; import 201; PATCH 200; errors 400, 401, 403 (editing a
platform food), 404, 422, 429, 500 (also 502 mapped to 500 when USDA is down).

**Acceptance criteria**
- Given a search term, then results come with servings (for example "1 cup cooked").
- Given a restriction on the client, then conflicting foods are excluded.
- Given USDA is unavailable, then 500 is returned with a retry message, and custom entry still works.
- Given I edit a platform food, then 403; custom foods of my gym are editable.

### US-28 Log food and see the day versus target
**Description**
As a client
I want to log foods by meal and see calories and macros left today
so that I can stay on target.

**Screens:** `ios-nutrition.dc.html`, `android-nutrition.dc.html` (week strip, "1,282 kcal left",
eaten 956, Protein 79 / 159 g, Breakfast, Lunch, Dinner "Nothing logged", "Add food").
**Endpoints:** `GET /clients/{client_id}/food-log`, `PUT .../food-log/{entry_id}`,
`DELETE .../food-log/{entry_id}`, `GET .../nutrition/days`.

**Backend responses:** GET 200; PUT 201 created or 200 replayed; DELETE 204; errors 400, 401,
403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I log 150 g of cooked chicken breast at lunch, then the entry stores a snapshot of
  nutrients, and the totals show 248 kcal and 46.5 g protein for that line.
- Given the same entry id is sent twice, then the second response is 200 with no duplicate.
- Given I edit a food later, then past entries do not change.
- Given a quantity of 0 or less, then 422.
- Given a day with no logs, then each meal shows "Nothing logged" and an "Add food" action.
- Given I pick another day in the week strip, then that day's totals load.
- An on-target day means calories within 10% and protein at 90% or more (gym setting).

### US-29 Manage supplements
**Description**
As a trainer or nutritionist
I want to record a client's supplements with dose, timing and dates
so that supplementation is tracked (no dosing advice is generated by the app).

**Endpoints:** `GET/POST /supplements`, `GET/POST /clients/{client_id}/supplements`,
`PATCH .../supplements/{client_supplement_id}`.

**Backend responses:** 200 / 201 / 200; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I add creatine with dose and unit, then 201.
- Given I stop a supplement, then 200 with an end date and history stays.
- Given a missing unit, then 422.
- The app shows no recommended dose of its own.

---

## Epic 7. Rules and recommendations

### US-30 Review the recommendation inbox
**Description**
As a trainer
I want a list of pending recommendations (stalled cut, losing too fast, low protein, missed
check-in) with the data that triggered them
so that I can decide quickly with the evidence in front of me.

**Screens:** `web-dashboard` "Needs your review"; `web-client` "Pending, Rule: cut stalled for 2
weeks". **Endpoints:** `GET /recommendations`, `GET /clients/{client_id}/recommendations`,
`GET .../recommendations/{recommendation_id}`.

**Backend responses:** 200; errors 400, 401, 403, 404, 429, 500.

**Acceptance criteria**
- Then each item shows client, rule name, plain explanation, the trigger inputs and options.
- Given a rule is in cooldown (default 14 days), then no duplicate item appears.
- Given I filter by status, then only that status is returned.
- Given none are pending, then an empty state confirms "Nothing needs your review".

### US-31 Approve, edit or dismiss a recommendation
**Description**
As a trainer
I want to approve, edit or dismiss a suggestion
so that the plan changes only when a human has decided.

**Screens:** `web-client` ("Lower calories by 150 a day", "Add one 30 minute cardio session",
"Approve and send to Chris", "Dismiss"). **Endpoint:**
`POST /clients/{client_id}/recommendations/{recommendation_id}/decision`.

**Backend responses:** 200 decision applied; 400, 401, 403, 404; **409** already decided;
**422** invalid change; 429; 500.

**Acceptance criteria**
- Given I approve "lower calories 150", then 200, a new nutrition plan is created
  (2,238 to 2,088 kcal, carbs 261 to 224 g) and the client is notified.
- Given the change would put calories below the client's BMR, then 422.
- Given the recommendation was already decided, then 409.
- Given I dismiss, then 200 and it is not re-suggested during the cooldown.
- Given I am a client, then 403.
- The decision, who made it and when are recorded.

### US-32 Configure rules and run them
**Description**
As a gym admin
I want to edit rule thresholds (clone platform rules) and run the rules for a client now
so that suggestions match my gym's standards.

**Endpoints:** `GET/POST /rules`, `GET/PATCH /rules/{id}`, `POST /rules/{id}/clone`,
`POST /clients/{client_id}/rules/evaluate`, `GET /clients/{client_id}/rule-evaluations`.

**Backend responses:** 200 / 201 / 200; evaluate 200; errors 400, 401, 403 (editing a platform
rule), 404, 409 duplicate code, 422 invalid condition, 429, 500.

**Acceptance criteria**
- Given a platform rule, when I edit it, then 403; when I clone it, then 201 and I edit the copy.
- Given an invalid condition document, then 422 names the problem.
- Given I run evaluation now, then 200 with matched rules and their inputs.
- Given a safety rule matches, then it blocks the action until cleared rather than suggesting.
- Evaluation history is returned with the inputs of each run.

---

## Epic 8. Privacy, compliance and calculators

### US-33 Record consents
**Description**
As a client
I want to see and decide what I agree to (data processing, photos, sharing)
so that my health data is used only with my consent.

**Endpoints:** `GET/POST /consents`.

**Backend responses:** 200; 201; errors 400, 401, 403, 404, 422 (unknown policy version), 429, 500.

**Acceptance criteria**
- Given a decision, then it is stored with the policy version and time.
- Given I withdraw consent, then a new row is added (history kept) and dependent features
  (for example photos) stop being available.

### US-34 Request data export or erasure
**Description**
As a client
I want to request an export or deletion of my data and follow its status
so that I can exercise my privacy rights.

**Endpoints:** `GET/POST /data-requests`, `GET/PATCH /data-requests/{request_id}`.

**Backend responses:** 200; POST 201; PATCH 200; errors 400, 401, 403, 404, 422, 429, 500.

**Acceptance criteria**
- Given I request erasure, then 201 and the status shows "received".
- Given a gym admin processes it, then PATCH 200 moves it through its statuses.
- Given erasure completes, then all client-owned rows are removed from one key and an audit
  entry remains.
- Given I am a client, then I only see my own requests.

### US-35 Read the audit log
**Description**
As a gym admin or platform admin
I want to read who accessed which client data and why
so that I can prove compliance and investigate access.

**Endpoint:** `GET /audit-log`.

**Backend responses:** 200 paged; 400 (bad filter or range), 401, 403, 404, 429, 500.

**Acceptance criteria**
- Given a trainer reads a client record, then a row exists with who, what, when.
- Given platform support accesses a client, then a reason is required and shown.
- Given I am a trainer or client, then 403.
- The log is append-only: no update or delete operation exists.

### US-36 Use calculators
**Description**
As a trainer
I want Navy body fat, BMR, estimated 1RM and nutrition target calculators
so that I get consistent, versioned numbers without a spreadsheet.

**Endpoints:** `POST /calculators/navy-body-fat`, `/bmr`, `/e1rm`, `/nutrition-targets`.

**Backend responses:** 200 with value, unit, formula code and version; errors 400, 401, 403,
422, 429, 500.

**Acceptance criteria**
- Given a male, 178 cm, waist 88.6, neck 39.0, then Navy body fat is 18.5%.
- Given 80 kg for 8 reps, then Epley 101.3 kg and Brzycki 99.3 kg.
- Given a female with no hip, then 422.
- Given Mifflin-St Jeor inputs of the sample client, then BMR is 1,804 kcal.
- Calculations are stateless and store nothing.

---

## Delivery order (from the research roadmap)

1. Phase 1 (core): US-01 to US-11, US-16 to US-24, US-33, US-35.
2. Phase 2 (nutrition and progress): US-12 to US-15, US-25 to US-29, US-36.
3. Phase 3 (rules and compliance tools): US-30 to US-32, US-34.

## Open items to confirm

- 500 is not documented in `openapi.yaml`; add a shared error response for it.
- Whether clients log their own food or coaches only assign plans (decides how early US-28 ships).
- Which countries and states launch first (consent wording and retention for US-33 and US-34).
- The design boards have no screen for gym settings, rules configuration, consents or data
  requests; US-02, US-03, US-17, US-32 to US-35 need new boards before implementation
  (constitution VIII).
