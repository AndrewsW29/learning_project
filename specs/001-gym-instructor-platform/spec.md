# Feature Specification: Gym Instructor Platform

**Feature Branch**: `001-gym-instructor-platform`

**Created**: 2026-12-12

**Status**: Draft

**Input**: User description: "Gym instructor platform described in FEATURE.md (US-01 to US-36): a multi-gym service where coaches manage clients, programs, nutrition and safety on the web, and clients train, log food and track progress on their phones."

## User Scenarios & Testing *(mandatory)*

Roles: platform admin, gym admin, trainer, nutritionist, client. Detailed per-story acceptance rules live in `FEATURE.md` (US-xx); this spec groups them into journeys by priority.

### User Story 1 - Safe onboarding of a gym, its staff and a client (Priority: P1)

A platform admin creates a gym, the gym admin invites staff and creates a client, assigns a trainer, and the client completes a health screening. If the screening raises a flag, a coach records medical clearance before training starts.

**Why this priority**: Nothing else works without a gym, people and a safety gate. Safety flags must block training.

**Independent Test**: Create a gym, invite a trainer, add a client, submit a screening with one "yes" answer, confirm the client is blocked, record clearance, confirm the block lifts.

**Acceptance Scenarios**:

1. **Given** a platform admin, **When** they create a gym with a unique name, **Then** the gym appears in the list; a duplicate is rejected.
2. **Given** a gym admin, **When** they invite an email as trainer, **Then** the member shows as "invited"; a repeat invite is rejected with a message to edit the member.
3. **Given** a client with any "yes" answer on the health screening, **When** a program or session is started, **Then** it is blocked until clearance (who cleared, date) is recorded.
4. **Given** a trainer not assigned to a client, **When** they open that client, **Then** access is denied.

---

### User Story 2 - Client trains with a program and logs workouts, even offline (Priority: P1)

A trainer builds a program (days, exercises, sets, reps, RIR, rest) and assigns it. The client sees Today, starts the workout, logs sets with previous results and a rest timer, and finishes with a session effort rating and notes.

**Why this priority**: This is the core daily value for clients and coaches.

**Independent Test**: Assign a program, open Today, log sets offline, reconnect, finish the session, and check the summary and history.

**Acceptance Scenarios**:

1. **Given** a new exercise in a program, **When** added, **Then** it starts at 3 sets of 8 to 12 reps at 2 RIR and weekly sets per muscle show low or high without blocking save.
2. **Given** the phone is offline, **When** the client logs sets, **Then** they are kept and synced in order later with no duplicates after a retry.
3. **Given** a warm-up set, **When** volume or estimated 1RM is computed, **Then** it is excluded.
4. **Given** a client with an active injury, **When** an exercise loads that area, **Then** a warning shows before starting and the coach's exercise picker hides or flags it.
5. **Given** a session with no working sets, **When** the client taps Finish, **Then** they are offered to discard it.

---

### User Story 3 - Coach dashboard orders clients by what needs attention (Priority: P1)

A trainer opens a dashboard of their clients with summary tiles and status chips, sorted safety first, then recommendations, then overdue check-ins, then on track.

**Why this priority**: It turns data into action for coaches and surfaces safety issues.

**Independent Test**: With clients in each status, open the dashboard and verify tiles, chips, sort order and that safety flags cannot be dismissed.

**Acceptance Scenarios**:

1. **Given** a trainer, **When** they open the dashboard, **Then** they see only assigned clients (a gym admin sees the whole gym).
2. **Given** a safety flag, **When** the page loads, **Then** it is visible without interaction and can only be removed by recording clearance.
3. **Given** the service fails, **When** the dashboard loads, **Then** an inline error with Retry shows and no stale numbers appear.

---

### User Story 4 - Check-ins, photos and progress tracking (Priority: P2)

A client logs weight (and, when due, tape and body fat), uploads private progress photos, and sees weight trend and goal progress. Coaches review the same data, weekly summaries, weekly hard sets and estimated 1RM.

**Why this priority**: It closes the feedback loop but needs a working client first.

**Independent Test**: Log check-ins over several weeks and verify trend, "This week", "To goal", and photo privacy.

**Acceptance Scenarios**:

1. **Given** a weight outside 20 to 400 kg or body fat outside 2 to 70%, **When** saved, **Then** it is rejected naming the field; a jump over 3 kg is saved with a confirm warning.
2. **Given** the same check-in is sent twice, **When** the second arrives, **Then** no duplicate is created.
3. **Given** a staff member views a photo, **When** it opens, **Then** an audit entry is recorded; access links expire quickly.
4. **Given** no check-ins, **When** the client opens Progress, **Then** an empty state offers "Log weight" with no placeholder numbers.

---

### User Story 5 - Goals, training styles and nutrition plans (Priority: P2)

A trainer sets a goal from a template; a nutritionist or trainer calculates targets and saves a nutrition plan and meal plan; a gym admin tunes training styles.

**Why this priority**: Personalizes the plan; depends on clients and check-ins.

**Independent Test**: Create a cut goal for the sample client (84.7 kg, TDEE 2,797 kcal, 20% deficit) and confirm targets of 2,238 kcal, 159 g protein, 62 g fat, 261 g carbs.

**Acceptance Scenarios**:

1. **Given** a goal needing more than 1% body weight loss per week, **When** saved, **Then** a warning and coach sign-off are required.
2. **Given** a target below the client's resting energy need, **When** saved, **Then** it is rejected with the reason.
3. **Given** a new plan, **When** saved, **Then** the previous open plan is closed and kept in history.
4. **Given** a food that conflicts with a client's allergy, **When** added to a meal plan, **Then** it is rejected.

---

### User Story 6 - Client logs food and sees the day against target (Priority: P2)

A client searches or imports foods, logs them by meal, and sees calories and macros left today.

**Why this priority**: Daily nutrition tracking is the second main client habit.

**Independent Test**: Log 150 g of cooked chicken breast at lunch and confirm 248 kcal and 46.5 g protein; log the same entry twice and confirm one row.

**Acceptance Scenarios**:

1. **Given** a restriction on the client, **When** they search foods, **Then** conflicting foods are excluded.
2. **Given** a food is edited later, **When** past days are viewed, **Then** past entries do not change.
3. **Given** the public food database is unavailable, **When** importing, **Then** a retry message shows and custom food entry still works.

---

### User Story 7 - Health notes: injuries, allergies and supplements (Priority: P2)

Clients and coaches record injuries, allergies and dietary restrictions, and coaches record supplements (without app-made dosing advice).

**Why this priority**: Feeds the safety filters of training and nutrition.

**Independent Test**: Record a left shoulder injury and a peanut allergy and confirm the exercise and food filters react.

**Acceptance Scenarios**:

1. **Given** an active injury, **When** marked resolved, **Then** the affected exercises become available again.
2. **Given** a stopped supplement, **When** viewed, **Then** it shows an end date and stays in history.

---

### User Story 8 - Recommendations and rules the coach decides on (Priority: P3)

The platform proposes changes (stalled cut, losing too fast, low protein, missed check-in) with the data that triggered them. A trainer approves, edits or dismisses; a gym admin tunes rule thresholds. Plans change only when a human decides.

**Why this priority**: High value, but needs plans and check-ins in place.

**Independent Test**: Trigger a stalled-cut rule, approve "lower calories by 150" and confirm a new plan of 2,088 kcal and a client notification.

**Acceptance Scenarios**:

1. **Given** a rule in cooldown (default 14 days), **When** evaluated, **Then** no duplicate item appears.
2. **Given** a recommendation already decided, **When** decided again, **Then** it is rejected.
3. **Given** a safety rule matches, **When** evaluated, **Then** the action is blocked until cleared instead of suggested.

---

### User Story 9 - Privacy, consent, audit and calculators (Priority: P3)

Clients record and withdraw consents and request data export or erasure. Admins read an append-only audit log. Trainers use calculators (Navy body fat, BMR, estimated 1RM, nutrition targets).

**Why this priority**: Required for compliance at launch; builds on all other data.

**Independent Test**: Withdraw photo consent and confirm photos become unavailable; request erasure and confirm status and audit trail.

**Acceptance Scenarios**:

1. **Given** a male, 178 cm, waist 88.6, neck 39.0, **When** Navy body fat is calculated, **Then** the result is 18.5%.
2. **Given** 80 kg for 8 reps, **When** estimated, **Then** two formulas give 101.3 kg and 99.3 kg.
3. **Given** a trainer or client, **When** they open the audit log, **Then** access is denied.

### Edge Cases

- A phone is off or alerts are denied: the notification still appears in the in-app list.
- An export link is opened after it expires or by another person: it is refused and the client can request a new one.
- A person is a trainer in one gym and a client in another: roles are separate per gym.
- A cross-gym identifier is used: the resource appears as not found, never as forbidden.
- Network drops mid-save: nothing typed is lost and retry is safe (no duplicates).
- Too many requests: user is told to wait and the action retries automatically.
- Unexpected failure: plain message, trace id, no internal details.
- Client deletes a session or photo: weekly totals and views update.
- Editing platform-owned exercises, foods, styles or rules: refused; a copy can be edited.
- A body fat reading is old or uses a different method: it is not compared with other methods.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST isolate every gym's data; every request is authenticated and limited to the user's gym and role.
- **FR-002**: System MUST support roles platform admin, gym admin, trainer, nutritionist and client, held per gym membership.
- **FR-003**: Users MUST be able to view and edit their profile and choose metric or imperial display (stored values stay metric).
- **FR-004**: Platform admins MUST be able to create, update and soft-delete gyms; gym admins MUST be able to invite and manage staff.
- **FR-005**: Staff MUST be able to create and edit clients (valid height 100 to 250 cm) and gym admins MUST be able to assign and end trainer or nutritionist assignments with history kept.
- **FR-006**: System MUST collect the PAR-Q+ screening with full answers and a signature date, flag clearance when any answer is "yes", and block programs and sessions until clearance is recorded.
- **FR-007**: System MUST record injuries, allergies and restrictions; exercises and foods that conflict MUST be hidden or flagged (food filtering is a hard filter).
- **FR-008**: Clients MUST be able to log check-ins with hard limits and soft warnings, append-only history and no duplicates on retry.
- **FR-009**: System MUST store progress photos privately with short-lived access and audit staff views.
- **FR-010**: System MUST show weight, body fat and strength trends, weekly summaries, weekly hard sets per muscle (secondary muscle counts half) and estimated 1RM.
- **FR-011**: Trainers MUST be able to set one active goal per client from templates, with a warning and sign-off above 1% body weight loss per week.
- **FR-012**: System MUST provide an exercise library with search, injury-aware filtering, platform and gym exercises, cloning and retiring.
- **FR-013**: Trainers MUST be able to build, clone and assign programs with weekly volume feedback; edits to a copy never change the template.
- **FR-014**: Clients MUST be able to log workouts (weight, reps, effort, warm-up flag) with previous results, a rest timer and offline use; syncing MUST be ordered and duplicate-free.
- **FR-015**: System MUST calculate versioned nutrition targets and keep the formula name and version with every saved number, with a safety floor.
- **FR-016**: System MUST support nutrition plans, meal plans from templates, food search, custom and public-database foods, food logging with a nutrient snapshot, and day totals against target.
- **FR-017**: System MUST record supplements without producing dosing advice.
- **FR-018**: System MUST generate recommendations from rules with cooldown, let trainers approve, edit or dismiss them, and record who decided and when.
- **FR-019**: Gym admins MUST be able to clone and edit rules and training styles; platform items are read-only.
- **FR-020**: Clients MUST be able to record and withdraw consents (history kept) and request data export or erasure; erasure removes client-owned data and keeps an audit entry.
- **FR-026**: System MUST notify people of events that need them: the coach when a client records an injury, a client when a recommendation is approved and sent, and staff when invited. Notifications appear in an in-app list on web, iOS and Android, and as a phone alert on iOS and Android; users can mark them read.
- **FR-027**: Clients MUST be able to download an export of all their own data after requesting it; the download link expires after 15 minutes and only the client can use it.
- **FR-021**: System MUST keep an append-only audit log of staff reads of client data, clearances and admin actions, readable only by admins.
- **FR-028**: Photo links expire after 5 minutes, and the meal-plan calorie tolerance defaults to 10% per gym setting.
- **FR-022**: System MUST offer stateless calculators for Navy body fat, BMR, estimated 1RM and nutrition targets.
- **FR-023**: Every screen MUST show loading, empty, error and success states, follow the shared design language, and meet WCAG 2.1 AA.
- **FR-024**: System MUST handle rate limiting and unexpected errors with plain messages and without losing user input.
- **FR-025**: System MUST be available as a coach web workspace and as client apps on iOS and Android, where Android covers Today, Workout and Nutrition per the available design boards.

### Frontend Applications

Three client projects live under `frontend/`. Each builds, tests and starts on its own and talks to the backend only through the published API contract (`docs/swagger/openapi.yaml`). All three share one iOS-inspired design language (tokens, type scale, radii, status chips, rings always paired with a number); only navigation differs by platform.

**Angular (`frontend/angular-gym`): coach web workspace**
- **Users**: trainer, nutritionist, gym admin, platform admin.
- **Framework**: Angular with Tailwind, strict TypeScript, ESLint and Prettier, unit tests with Karma/Jasmine.
- **Navigation**: left sidebar (Dashboard, Clients, Programs, Nutrition plans, Exercise library, Gym settings), search at the top, main action at top right, breadcrumb above the title, side panels or dialogs.
- **Screens**: coach dashboard (US-04), clients and client detail with tabs Overview, Training, Nutrition, Check-ins, Notes (US-05 to US-10, US-14, US-15), goals (US-16), program editor with weekly volume (US-18 to US-21), nutrition and meal plans (US-25, US-26, US-29), recommendation inbox (US-30, US-31), gym settings: members, training styles, rules, data requests, audit log (US-02, US-03, US-17, US-32, US-34, US-35), calculators (US-36).
- **FR-FE-01**: Unsaved program edits MUST prompt to save or discard on leave, and a failed save MUST keep edits on screen with Retry.
- **FR-FE-02**: Safety flags MUST be visible on load and not dismissible from the dashboard.

**iOS (`frontend/ios-gym`): client app**
- **Users**: client.
- **Framework**: native Swift with SwiftUI, async/await networking, secure token storage in the Keychain, unit tests with XCTest, SwiftLint.
- **Navigation**: tab bar with four tabs (Today, Train, Eat, Progress), large titles, chevron and edge-swipe back, page sheets with a grabber, full-width blue main button.
- **Screens**: Today (US-22), workout logging with set table and rest timer (US-23, US-24), Nutrition with week strip and food log (US-27, US-28), Progress with Weight, Body fat and Strength tabs, check-in and photos (US-11 to US-13, US-15), health (screening, injuries, restrictions: US-07, US-09, US-10), profile (US-01), consents and data requests (US-33, US-34).
- **FR-FE-03**: Workout and food logging MUST work offline, store entries on the device and sync in order without duplicates.

**Android (`frontend/android-gym`): client app**
- **Users**: client.
- **Framework**: native Kotlin with Jetpack Compose, Gradle, local database and background sync for offline use, unit tests, ktlint and detekt.
- **Navigation**: top app bar with bottom navigation, extended floating action button, system back gesture, modal bottom sheets; touch targets at least 48 dp.
- **Screens**: Today (US-22), Workout (US-23, US-24), Nutrition (US-27, US-28), profile (US-01), consents and data requests (US-33, US-34). Progress follows once an Android board exists.
- **FR-FE-04**: Android MUST match the iOS behavior for the same screens (same data, states and rules), differing only in navigation patterns.

**Shared frontend rules**
- **FR-FE-05**: Every screen MUST show loading, empty, error and success states, and a failed request MUST never lose what the user typed.
- **FR-FE-06**: On "too many requests" every app MUST show "Too many requests, try again in a moment" and retry after the wait.
- **FR-FE-07**: Colors, type sizes and radii MUST come from shared design tokens, not hard-coded values, and meet WCAG 2.1 AA with numbers readable by screen readers.
- **FR-FE-08**: A new screen MUST have a design board in `docs/UX-UI/project/` before it is built.

### Key Entities

- **Gym**: tenant that owns all data below.
- **User / Membership**: a person and their role in one gym.
- **Client**: a client membership's profile (birth date, sex used for calculations, height, equipment, activity level).
- **Staff Assignment**: link between a client and a trainer or nutritionist, with dates.
- **Screening / Clearance**: health questionnaire and the record that a professional cleared the client.
- **Injury, Restriction**: health constraints that filter exercises and foods.
- **Check-in, Photo**: dated measurements and private images.
- **Goal / Goal Template, Training Style**: target and defaults for training and nutrition.
- **Exercise, Program, Workout Session, Set**: training plan and what was actually done.
- **Nutrition Plan, Meal Plan, Meal Template, Food, Food Log Entry, Supplement**: nutrition plan and intake.
- **Rule, Recommendation, Rule Evaluation**: automated suggestions and their evidence.
- **Consent, Data Request, Audit Entry**: privacy and compliance records.
- **Notification, Device Token**: a message for one user and the phone registration used to alert them.
- **Data Export**: the archive produced for a completed export request.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: A coach can create a client and assign a program in under 5 minutes.
- **SC-002**: A client can log a full workout of 20 sets in under 3 minutes of interaction time, with no data loss when offline.
- **SC-003**: 100% of flagged clients are blocked from starting a program or session until clearance is recorded.
- **SC-004**: 0 records from another gym are ever visible to a user (verified for every kind of record).
- **SC-005**: The dashboard shows safety-flagged clients first on load, with no interaction needed, in 100% of cases.
- **SC-006**: Reference calculations (Navy 18.5%, Epley 101.3 kg, BMR 1,804 kcal, targets 2,238 kcal) match expected values exactly.
- **SC-007**: 95% of screens load usable content in under 2 seconds on a normal mobile connection.
- **SC-008**: Retrying any save after a network drop creates no duplicate records.
- **SC-009**: Every screen passes an accessibility check at WCAG 2.1 AA.
- **SC-011**: 95% of notifications appear in the in-app list within 1 minute of the event.
- **SC-010**: 90% of first-time clients log their first weight or workout without help.

## Assumptions

- Clients log their own food (FEATURE.md open item); coach-only assignment is out of scope for v1.
- Launch countries and consent wording are set later; consent text is versioned so it can change.
- Gym settings, rules, consents, data requests and audit log have no design board yet; boards are created before building them.
- Android has no Progress board yet; Progress ships on iOS and web first.
- Platform defaults (rules, styles, exercises, foods) are provided by the platform and are read-only to gyms.
- The documented error list in the API contract will be extended with the unexpected-failure response.
- Where priorities conflict with dependencies, build order follows dependencies: injuries before training, goals before progress (see plan.md).
- Delivery follows FEATURE.md phases: core (US-01 to US-11, US-16 to US-24, US-33, US-35), then nutrition and progress, then rules and erasure.
- Frontend frameworks (Angular, native iOS, native Android) are named in "Frontend Applications" at the user's request. Backend technology (Quarkus, Java 21, Gradle) is decided in the plan.
