# Tasks: Gym Instructor Platform

**Input**: `specs/001-gym-instructor-platform/` (spec.md, plan.md, research.md, data-model.md, contracts/, quickstart.md), `FEATURE.md` (stories F-01 to F-36), `docs/swagger/openapi.yaml`, `docs/database/schema.sql`, `docs/UX-UI/project/*.dc.html`
**Tests**: INCLUDED. Constitution III makes TDD mandatory: write the failing test first.
**Organization**: tasks are grouped by the 9 user stories in `spec.md` (US1 to US9). Each task names the FEATURE.md story it implements as `(F-xx)` so detailed acceptance rules are one lookup away.

## Format: `- [ ] [ID] [P?] [Story] Description with file path`
- **[P]**: can run in parallel (different files, no unfinished dependency)
- **[US1..US9]**: user story from `spec.md`

## Paths
- **Backend**: `backend/gym-service/` (Quarkus latest stable, Java 21, Gradle). Code in `src/main/java/com/gym/<context>/{domain,application,infrastructure,api}`; tests in `src/test/java/com/gym/<context>/`.
- **Angular (coach web)**: `frontend/angular-gym/src/app/`
- **iOS (client)**: `frontend/ios-gym/GymApp/` (SwiftUI)
- **Android (client)**: `frontend/android-gym/app/src/main/java/com/gym/app/` (Compose). Android covers Today, Workout, Nutrition, profile, consents and data requests only (no other boards yet).

---

## Phase 1: Setup

- [X] T001 Check the existing scaffolds in `frontend/ios-gym/BankMobile`, `frontend/ios-gym/sale`, and `frontend/android-gym/app` (they look like another project). List what to keep or delete in `frontend/SCAFFOLD_REVIEW.md` and get approval before deleting anything.
- [X] T002 Generate the Quarkus project in `backend/gym-service/` with the latest stable Quarkus (check https://code.quarkus.io), Java 21 and Gradle (Kotlin DSL). Extensions: rest-jackson, hibernate-orm-panache, jdbc-postgresql, flyway, smallrye-openapi, smallrye-jwt or oidc, smallrye-health, hibernate-validator, micrometer, smallrye-fault-tolerance. Set `java { toolchain { languageVersion = JavaLanguageVersion.of(21) } }` in `backend/gym-service/build.gradle.kts`.
- [X] T003 [P] Add test dependencies (JUnit 5, REST Assured, Testcontainers PostgreSQL 16, AssertJ, JaCoCo with 80% gate on `domain` and `application`) in `backend/gym-service/build.gradle.kts`
- [X] T004 [P] Add Spotless and Checkstyle config in `backend/gym-service/config/checkstyle/checkstyle.xml` and wire into `backend/gym-service/build.gradle.kts`
- [X] T005 [P] Create the package skeleton `domain/application/infrastructure/api` for each context under `backend/gym-service/src/main/java/com/gym/` with `package-info.java` files
- [X] T006 [P] Add an ArchUnit test that fails if `domain` imports Quarkus, JPA or Jackson in `backend/gym-service/src/test/java/com/gym/ArchitectureTest.java`
- [X] T007 [P] Create `backend/gym-service/src/main/resources/application.properties` with dev, test and prod profiles, datasource from env vars, no secrets in source
- [X] T008 [P] Create `backend/gym-service/Dockerfile` and `docker-compose.yml` (PostgreSQL 16, Keycloak dev realm) at `backend/`
- [X] T009 [P] Create CI workflow running build, test, Spotless, Checkstyle for the backend in `.github/workflows/backend.yml`
- [X] T010 Verify the Angular project builds and tests run: `frontend/angular-gym/package.json`, `angular.json`; upgrade to the latest Angular if older, and keep Tailwind. Add ESLint and Prettier configs in `frontend/angular-gym/`
- [X] T011 [P] Create the iOS project `frontend/ios-gym/GymApp/` (XcodeGen `project.yml`, SwiftUI, iOS 17+, SPM) with a `GymAppTests` target and SwiftLint config `frontend/ios-gym/GymApp/.swiftlint.yml`
- [X] T012 [P] Verify or create the Android project in `frontend/android-gym/app/build.gradle.kts` (Kotlin, Compose, Hilt, Room, Retrofit, WorkManager) with ktlint and detekt configs
- [X] T013 [P] Add CI workflows `.github/workflows/angular.yml`, `.github/workflows/ios.yml`, `.github/workflows/android.yml` (lint, test, build)
- [X] T014 [P] Create shared design tokens (colors, type scale, radii from constitution UX standards) as `frontend/angular-gym/src/styles/tokens.scss`, `frontend/ios-gym/GymApp/DesignSystem/Tokens.swift`, `frontend/android-gym/app/src/main/java/com/gym/app/designsystem/Tokens.kt`
- [X] T015 Amend `.specify/memory/constitution.md` to 1.3.0: frontend folders `angular-gym`, `ios-gym`, `android-gym`; one service with context packages allowed; no Playwright for Angular (plan Complexity Tracking)
- [X] T016 [P] Add a pull request template requiring per-platform screenshots and a board match check in `.github/pull_request_template.md` (constitution VIII)

---

## Phase 2: Foundational (blocks all stories)

### Backend
- [X] T017 Update `docs/database/schema.sql` first with `notifications`, `device_tokens` and `data_exports` tables (data-model.md "Additions"), then add `docs/database/sample_data.sql` rows
- [X] T018 Add the new endpoints (notifications, device tokens, data export download) and the shared `ServerError` 500 response to `docs/swagger/openapi.yaml` before implementing them (contracts/README.md)
- [X] T019 Port `docs/database/schema.sql` into Flyway migrations `backend/gym-service/src/main/resources/db/migration/V1__schema.sql` (including row-level security) and `V2__reference_data.sql` (from `docs/database/sample_data.sql` reference rows only)
- [X] T020 Write failing test then implement JWT auth and gym-scoped tenant context (sets the gym id on the DB session for row-level security) in `backend/gym-service/src/main/java/com/gym/shared/infrastructure/TenantContextFilter.java`, test in `src/test/java/com/gym/shared/TenantContextFilterTest.java`
- [X] T021 Write test then implement role checks (`platform_admin`, `gym_admin`, `trainer`, `nutritionist`, `client`) as an annotation plus interceptor in `backend/gym-service/src/main/java/com/gym/shared/api/RolesAllowedForGym.java`
- [X] T022 Write test then implement the shared error model and exception mappers for 400, 401, 403, 404, 409, 422, 429, 500 (500 returns a trace id and no internals) in `backend/gym-service/src/main/java/com/gym/shared/api/ErrorMapper.java`, test in `src/test/java/com/gym/shared/api/ErrorMapperTest.java`
- [X] T023 [P] Write test then implement the rate limiter returning 429 with `Retry-After` in `backend/gym-service/src/main/java/com/gym/shared/infrastructure/RateLimitFilter.java`
- [X] T024 [P] Implement the audit log writer (append-only, who/what/when/reason) port and adapter in `backend/gym-service/src/main/java/com/gym/compliance/application/AuditLogger.java` and `.../infrastructure/AuditLogRepository.java`
- [X] T025 [P] Implement paging, filtering and soft-delete helpers in `backend/gym-service/src/main/java/com/gym/shared/infrastructure/`
- [X] T026 [P] Implement logging that never writes health or personal data in `backend/gym-service/src/main/java/com/gym/shared/infrastructure/SafeLogging.java`
- [X] T027 [P] Add the 500 response to `docs/swagger/openapi.yaml` as a shared `ServerError` response and reference it from every operation (FEATURE.md open item 1)
- [X] T028 Add a contract test that checks every implemented route against `docs/swagger/openapi.yaml` in `backend/gym-service/src/test/java/com/gym/ContractTest.java`
- [X] T029 Configure health, readiness and metrics endpoints in `backend/gym-service/src/main/resources/application.properties`

- [X] T030 [P] Add OpenTelemetry tracing and structured JSON logging config in `backend/gym-service/src/main/resources/application.properties` (research #15)
- [X] T031 [P] Add the object-storage port (signed upload and view links) and an S3-compatible dev container in `backend/gym-service/src/main/java/com/gym/shared/infrastructure/ObjectStorage.java` and `backend/docker-compose.yml` (research #7)
- [X] T032 [P] Add the Quarkus version record in `backend/gym-service/gradle.properties` after checking the latest stable on code.quarkus.io (research #1)

### Angular
- [X] T033 Create the API client layer generated from `docs/swagger/openapi.yaml` in `frontend/angular-gym/src/app/core/api/` (generator script `frontend/angular-gym/scripts/gen-api.sh`)
- [X] T034 Implement the auth service, token interceptor and 401 redirect to sign in in `frontend/angular-gym/src/app/core/auth/` with unit tests
- [X] T035 [P] Implement an error interceptor: 429 auto-retry after `Retry-After` with the message "Too many requests, try again in a moment"; 500 and network failures show an inline error with Retry in `frontend/angular-gym/src/app/core/http/error.interceptor.ts`
- [X] T036 [P] Build shared UI: status chip, stat tile, segmented tabs, empty/loading/error/success state components in `frontend/angular-gym/src/app/shared/ui/`
- [X] T037 [P] Build the app shell with the left sidebar (Dashboard, Clients, Programs, Nutrition plans, Exercise library, Gym settings), search and breadcrumb in `frontend/angular-gym/src/app/layout/`
- [X] T038 [P] Add role-based route guards in `frontend/angular-gym/src/app/core/auth/role.guard.ts`

### iOS
- [X] T039 Implement the API client (URLSession, async/await, DTOs checked against `docs/swagger/openapi.yaml`) in `frontend/ios-gym/GymApp/Core/API/APIClient.swift` with tests
- [X] T040 Implement sign-in, Keychain token storage and 401 handling in `frontend/ios-gym/GymApp/Core/Auth/`
- [X] T041 [P] Implement 429 retry and 500/offline error handling with a Retry view in `frontend/ios-gym/GymApp/Core/API/ErrorHandling.swift`
- [X] T042 [P] Build the tab bar shell (Today, Train, Eat, Progress) and shared components (status chip, ring with number, empty/loading/error views) in `frontend/ios-gym/GymApp/DesignSystem/` and `GymApp/App/RootView.swift`
- [X] T043 [P] Implement the local store and offline sync queue (ordered, idempotent replay) in `frontend/ios-gym/GymApp/Core/Sync/SyncQueue.swift` with tests

### Android
- [X] T044 Implement the Retrofit API client from `docs/swagger/openapi.yaml` in `frontend/android-gym/app/src/main/java/com/gym/app/core/api/` with tests
- [X] T045 Implement sign-in, encrypted token storage and 401 handling in `frontend/android-gym/app/src/main/java/com/gym/app/core/auth/`
- [X] T046 [P] Implement 429 retry and 500/offline error handling in `frontend/android-gym/app/src/main/java/com/gym/app/core/api/ErrorHandling.kt`
- [X] T047 [P] Build the shell (top app bar, bottom navigation) and shared Compose components (chip, ring with number, empty/loading/error) in `frontend/android-gym/app/src/main/java/com/gym/app/designsystem/` and `.../app/RootScreen.kt`
- [X] T048 [P] Implement the Room store and WorkManager sync queue (ordered, idempotent) in `frontend/android-gym/app/src/main/java/com/gym/app/core/sync/` with tests

### Dev identity provider and notifications
- [X] T049 Create the Keycloak dev realm `backend/keycloak/gym-realm.json` (roles platform_admin, gym_admin, trainer, nutritionist, client; one test user per role; two gyms) and mount it in `backend/docker-compose.yml`; add a local test signing key for tests in `backend/gym-service/src/test/resources/`
- [X] T050 Verify `docker compose up` in `backend/` starts PostgreSQL 16 and Keycloak, and that `./gradlew quarkusDev` connects and applies migrations (fixes the T008 gap)
- [X] T051 [P] Write test then implement the `Notifier` port with in-app records and an APNs/FCM adapter (stub in dev) in `backend/gym-service/src/main/java/com/gym/compliance/application/Notifier.java` and `.../infrastructure/PushNotifier.java`, test in `src/test/java/com/gym/compliance/NotifierTest.java`
- [X] T052 [P] Write test then implement `GET /notifications`, `POST /notifications/{id}/read`, `PUT /device-tokens/{token_id}` in `backend/gym-service/src/main/java/com/gym/compliance/api/NotificationResource.java`
- [X] T053 [P] Build the notification bell and list in `frontend/angular-gym/src/app/layout/notifications/` with tests
- [X] T054 [P] Register for push, store the device token and show the in-app list in `frontend/ios-gym/GymApp/Features/Notifications/` with tests
- [X] T055 [P] Register for push, store the device token and show the in-app list in `frontend/android-gym/app/src/main/java/com/gym/app/features/notifications/` with tests

### Injury backend (needed by the US2 exercise filter; client screens stay in US7)
- [X] T056 [P] (F-09) Write failing tests for `/injuries` (201, 200 resolve, 422 unknown body part) in `backend/gym-service/src/test/java/com/gym/client/InjuryResourceTest.java`
- [X] T057 (F-09) Implement the `Injury` entity, use cases, `InjuryResource` and a coach notification event in `backend/gym-service/src/main/java/com/gym/client/`

### Design boards (constitution VIII: board before screen)
- [X] T058 [P] Create boards for PAR-Q+ screening, injuries and restrictions in `docs/UX-UI/project/ios-health.dc.html` and add them to `canvas.json`
- [X] T059 [P] Create the progress photos board in `docs/UX-UI/project/ios-photos.dc.html`
- [X] T060 [P] Create profile and units boards for web, iOS and Android in `docs/UX-UI/project/web-profile.dc.html`, `ios-profile.dc.html`, `android-profile.dc.html`
- [X] T061 [P] Create the web boards for clients list and form, goals, exercise library, supplements, calculators in `docs/UX-UI/project/web-clients.dc.html`, `web-goals.dc.html`, `web-exercises.dc.html`, `web-supplements.dc.html`, `web-calculators.dc.html`
- [X] T062 [P] Create the web boards for nutrition plans, meal plan and the recommendation inbox in `docs/UX-UI/project/web-nutrition-plans.dc.html`, `web-recommendations.dc.html`
- [X] T063 [P] Create the data requests boards for web admin and mobile, and the Android consents board in `docs/UX-UI/project/web-data-requests.dc.html`, `ios-data-requests.dc.html`, `android-consents.dc.html`, `android-data-requests.dc.html`
- [X] T064 [P] Create the notifications bell and list board for all three apps in `docs/UX-UI/project/notifications.dc.html`

**Checkpoint**: auth, tenancy, errors, audit and clients' shells work. Stories can start.

---

---

---

## Phase 3: User Story 1 - Safe onboarding of a gym, its staff and a client (Priority: P1)

### US1 / F-02 Create and manage a gym (tenant)
**Independent test**: platform admin creates a gym (201), duplicate gives 409, gym admin gets 403 on create/delete, delete soft-deletes.
- [X] T065 [P] [US1] (F-02) Write failing tests for gym CRUD, 409, 403, soft delete and cross-gym 404 in `backend/gym-service/src/test/java/com/gym/identity/GymResourceTest.java`
- [X] T066 [US1] (F-02) Implement the `Gym` aggregate, use cases and `GymResource` in `backend/gym-service/src/main/java/com/gym/identity/` (domain, application, infrastructure, api)
- [X] T067 [US1] (F-02) Create a board for gym settings in `docs/UX-UI/project/web-gym-settings.dc.html` and add it to `canvas.json` (FEATURE.md open item 4)
- [X] T068 [US1] (F-02) Build the gyms list and gym form (platform admin only) with tests in `frontend/angular-gym/src/app/features/gyms/`

### US1 / F-01 View and update my profile
**Independent test**: sign in, `GET /me` shows name and roles, switch to imperial, `PATCH /me` returns 200, weights show in lb.
- [X] T069 [P] [US1] (F-01) Write failing tests for `GET/PATCH /me` (200, 401, 422 unknown unit) in `backend/gym-service/src/test/java/com/gym/identity/MeResourceTest.java`
- [X] T070 [US1] (F-01) Implement `User` and `Membership` aggregates and the `UpdateProfile` use case in `backend/gym-service/src/main/java/com/gym/identity/domain/` and `.../application/UpdateProfile.java`
- [X] T071 [US1] (F-01) Implement persistence and `MeResource` in `backend/gym-service/src/main/java/com/gym/identity/infrastructure/` and `.../api/MeResource.java`
- [X] T072 [P] [US1] (F-01) Build the profile and units settings page with unit conversion helper (stored metric, display lb) and tests in `frontend/angular-gym/src/app/features/profile/`
- [X] T073 [P] [US1] (F-01) Build the profile and settings screen with a units toggle and tests in `frontend/ios-gym/GymApp/Features/Profile/`
- [X] T074 [P] [US1] (F-01) Build the profile and settings screen with a units toggle and tests in `frontend/android-gym/app/src/main/java/com/gym/app/features/profile/`

### US1 / F-03 Invite and manage staff members
**Independent test**: gym admin invites a trainer (201, shows "invited"), second invite gives 409, trainer gets 403, deactivate removes access.
- [X] T075 [P] [US1] (F-03) Write failing tests for `/members` (201, 409, 403, 422 invalid role, deactivate) in `backend/gym-service/src/test/java/com/gym/identity/MemberResourceTest.java`
- [X] T076 [US1] (F-03) Implement the invitation and membership use cases (roles live on the membership) in `backend/gym-service/src/main/java/com/gym/identity/application/InviteMember.java` and `ChangeMembership.java`
- [X] T077 [US1] (F-03) Implement `MemberResource` and persistence in `backend/gym-service/src/main/java/com/gym/identity/`
- [X] T078 [US1] (F-03) Build the staff list and invite dialog under "Gym settings" with tests in `frontend/angular-gym/src/app/features/gym-settings/members/`

### US1 / F-05 Create and edit a client
**Independent test**: create a client (201), height 90 gives 422, duplicate gives 409, trainer-not-assigned gives 403/404, delete writes audit row.
- [X] T079 [P] [US1] (F-05) Write failing tests for client CRUD, 422 (height 100-250, non-client membership), 409, audit on staff read in `backend/gym-service/src/test/java/com/gym/client/ClientResourceTest.java`
- [X] T080 [US1] (F-05) Implement the `Client` aggregate with profile value objects (height, sex used for calculations, equipment, activity level) in `backend/gym-service/src/main/java/com/gym/client/domain/Client.java`
- [X] T081 [US1] (F-05) Implement create, update, soft-delete use cases and `ClientResource` CRUD in `backend/gym-service/src/main/java/com/gym/client/`
- [X] T082 [US1] (F-05) Build the client form (field label "Sex used for calculations", separate from gender) and the clients list/detail shell with tests in `frontend/angular-gym/src/app/features/clients/`

### US1 / F-06 Assign a trainer or nutritionist to a client
**Independent test**: admin assigns a trainer (201) and the trainer sees the client; assigning a client membership gives 422; ending keeps history.
- [X] T083 [P] [US1] (F-06) Write failing tests for `/clients/{id}/staff` (201, 422, end assignment, 403) in `backend/gym-service/src/test/java/com/gym/client/StaffAssignmentResourceTest.java`
- [X] T084 [US1] (F-06) Implement `StaffAssignment` and use cases, and enforce assignment scoping for trainers in `backend/gym-service/src/main/java/com/gym/client/`
- [X] T085 [US1] (F-06) Build the assignments panel on client detail with tests in `frontend/angular-gym/src/app/features/clients/staff-assignments/`

### US1 / F-07 Complete a health screening (PAR-Q+)
**Independent test**: all "no" returns 201 with no clearance needed; any "yes" flags clearance; missing signature date gives 422.
- [X] T086 [P] [US1] (F-07) Write failing tests for `/screenings` (all-no, any-yes, missing signature 422, client isolation 404) in `backend/gym-service/src/test/java/com/gym/client/ScreeningResourceTest.java`
- [X] T087 [US1] (F-07) Implement the `Screening` aggregate and `clearance_required` rule (store full answers) in `backend/gym-service/src/main/java/com/gym/client/domain/Screening.java` and application use case
- [X] T088 [US1] (F-07) Implement `ScreeningResource` in `backend/gym-service/src/main/java/com/gym/client/api/ScreeningResource.java`
- [X] T089 [P] [US1] (F-07) Build the PAR-Q+ form on a coach's behalf with tests in `frontend/angular-gym/src/app/features/clients/screening/`
- [X] T090 [P] [US1] (F-07) Build the PAR-Q+ questionnaire screen with tests in `frontend/ios-gym/GymApp/Features/Health/ScreeningView.swift`

### US1 / F-08 Record medical clearance
**Independent test**: record clearance on a flagged screening (200, flag gone); again gives 409; nutritionist gets 403; audit row written.
- [X] T091 [P] [US1] (F-08) Write failing tests for `POST .../clearance` (200, 409, 422, 403) in `backend/gym-service/src/test/java/com/gym/client/ClearanceResourceTest.java`
- [X] T092 [US1] (F-08) Implement `RecordClearance` use case with audit and the program/session start block for flagged clients in `backend/gym-service/src/main/java/com/gym/client/application/RecordClearance.java`
- [X] T093 [US1] (F-08) Build the "Safety" card and "Request clearance" / record clearance dialog in `frontend/angular-gym/src/app/features/clients/safety/`
- [X] T094 [US1] Accessibility check of every US1 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us1.md`

---

## Phase 4: User Story 2 - Client trains with a program and logs workouts, even offline (Priority: P1)

### US2 / F-18 Browse the exercise library with injury filtering
**Independent test**: with a shoulder injury and the toggle on, overhead presses are hidden; off, they show "Avoid for Chris" with the reason; equipment filter applies.
- [X] T095 [P] [US2] (F-18) Write failing tests for `GET /exercises` with client-aware filtering, `/muscles`, `/equipment` in `backend/gym-service/src/test/java/com/gym/training/ExerciseSearchResourceTest.java`
- [X] T096 [US2] (F-18) Implement exercise search with contraindication and equipment filters in `backend/gym-service/src/main/java/com/gym/training/application/SearchExercises.java` and `ExerciseResource`
- [X] T097 [US2] (F-18) Build the add-exercise panel (search, "Hide exercises Chris should avoid", "Safe for Chris", "Add anyway" confirmation that records the choice) per `web-program.dc.html` in `frontend/angular-gym/src/app/features/programs/exercise-picker/`

### US2 / F-19 Create, clone and retire exercises
**Independent test**: platform exercise edit gives 403, clone gives 201, missing primary muscle gives 422, retire keeps past logs.
- [X] T098 [P] [US2] (F-19) Write failing tests for exercise create, patch, delete, clone in `backend/gym-service/src/test/java/com/gym/training/ExerciseResourceTest.java`
- [X] T099 [US2] (F-19) Implement `Exercise` aggregate, clone and retire use cases in `backend/gym-service/src/main/java/com/gym/training/`
- [X] T100 [US2] (F-19) Build the exercise library page and form in `frontend/angular-gym/src/app/features/exercises/`

### US2 / F-20 Build a program
**Independent test**: new exercise starts at 3 x 8-12 @ 2 RIR, weekly sets per muscle flag low/high without blocking, rep_min>rep_max gives 422, leaving unsaved prompts, 500 keeps edits.
- [ ] T101 [P] [US2] (F-20) Write failing tests for programs and `PUT /programs/{id}/days` (201, 200, 422 per line, unknown exercise) in `backend/gym-service/src/test/java/com/gym/training/ProgramResourceTest.java`
- [ ] T102 [US2] (F-20) Implement the `Program` aggregate (days, exercise lines) and weekly volume calculation in `backend/gym-service/src/main/java/com/gym/training/domain/Program.java`
- [ ] T103 [US2] (F-20) Implement use cases and `ProgramResource` in `backend/gym-service/src/main/java/com/gym/training/`
- [ ] T104 [US2] (F-20) Build the program editor (tabs Workouts, Weekly volume, Notes, Assigned clients; 10-20 band chart; line table) in `frontend/angular-gym/src/app/features/programs/editor/`
- [ ] T105 [US2] (F-20) Add the unsaved-changes guard and retry-on-500 that keeps edits in `frontend/angular-gym/src/app/features/programs/editor/unsaved.guard.ts`

### US2 / F-21 Duplicate a template and assign a program
**Independent test**: clone for a client (201), template unchanged after edits, flagged client gives 422, other-gym client gives 404.
- [ ] T106 [P] [US2] (F-21) Write failing tests for `POST /programs/{id}/clone` and the clearance block in `backend/gym-service/src/test/java/com/gym/training/ProgramCloneTest.java`
- [ ] T107 [US2] (F-21) Implement `CloneProgram` use case with the clearance check in `backend/gym-service/src/main/java/com/gym/training/application/CloneProgram.java`
- [ ] T108 [US2] (F-21) Build "Duplicate" and "Assigned clients" in `frontend/angular-gym/src/app/features/programs/assign/`

### US2 / F-22 See today's plan (client)
**Independent test**: Today shows next day, kcal left, weight, workouts done; no program shows empty state; flagged screening replaces "Start workout" with an explanation.
- [ ] T109 [P] [US2] (F-22) Write failing tests for the aggregated today read (active program, nutrition day, flagged state) in `backend/gym-service/src/test/java/com/gym/training/TodayResourceTest.java`
- [ ] T110 [US2] (F-22) Implement the today query and `GET` endpoints in `backend/gym-service/src/main/java/com/gym/training/application/TodayPlan.java`
- [ ] T111 [P] [US2] (F-22) Build the Today screen per `docs/UX-UI/project/ios-today.dc.html` (ring with "956 of 2,238 kcal") in `frontend/ios-gym/GymApp/Features/Today/TodayView.swift`
- [ ] T112 [P] [US2] (F-22) Build the Today screen per `docs/UX-UI/project/android-today.dc.html` in `frontend/android-gym/app/src/main/java/com/gym/app/features/today/TodayScreen.kt`

### US2 / F-23 Log a workout (sets, rest timer, offline)
**Independent test**: replayed set PUT returns 200 and no duplicate, offline sets sync in order, warm-ups excluded from volume, RPE 11 gives 422, rest timer -15/+15/Skip works.
- [ ] T113 [P] [US2] (F-23) Write failing tests for idempotent `PUT` session and set (201 then 200), 422 (reps<0, RPE 1-10), cross-client 404 in `backend/gym-service/src/test/java/com/gym/training/WorkoutSessionResourceTest.java`
- [ ] T114 [US2] (F-23) Implement `WorkoutSession` and `SetEntry` aggregates (client-generated UUID, warm-up flag) in `backend/gym-service/src/main/java/com/gym/training/domain/`
- [ ] T115 [US2] (F-23) Implement use cases and `WorkoutSessionResource` in `backend/gym-service/src/main/java/com/gym/training/`
- [ ] T116 [P] [US2] (F-23) Build the workout screen (SET / PREVIOUS / KG / REPS / RPE table with tabular figures, "Add set", "Up next", rest timer, injury warning) per `ios-workout.dc.html` in `frontend/ios-gym/GymApp/Features/Workout/WorkoutView.swift`
- [ ] T117 [P] [US2] (F-23) Build the same screen per `android-workout.dc.html` in `frontend/android-gym/app/src/main/java/com/gym/app/features/workout/WorkoutScreen.kt`
- [ ] T118 [US2] (F-23) Wire offline set logging into the sync queue (iOS) in `frontend/ios-gym/GymApp/Features/Workout/WorkoutSync.swift` with tests
- [ ] T119 [US2] (F-23) Wire offline set logging into WorkManager sync (Android) in `frontend/android-gym/app/src/main/java/com/gym/app/features/workout/WorkoutSyncWorker.kt` with tests

### US2 / F-24 Finish, edit or delete a session
**Independent test**: Finish saves ended_at and session RPE (200) and shows volume and e1RM; no working sets offers discard; delete gives 204 and counts update.
- [ ] T120 [P] [US2] (F-24) Write failing tests for `PATCH` and `DELETE` session and the list in `backend/gym-service/src/test/java/com/gym/training/FinishSessionTest.java`
- [ ] T121 [US2] (F-24) Implement `FinishSession`, `DeleteSession` use cases and endpoints in `backend/gym-service/src/main/java/com/gym/training/`
- [ ] T122 [P] [US2] (F-24) Build the finish summary and history list in `frontend/ios-gym/GymApp/Features/Workout/FinishView.swift`
- [ ] T123 [P] [US2] (F-24) Build the finish summary and history list in `frontend/android-gym/app/src/main/java/com/gym/app/features/workout/FinishScreen.kt`
- [ ] T124 [US2] Accessibility check of every US2 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us2.md`

---

## Phase 5: User Story 3 - Coach dashboard orders clients by what needs attention (Priority: P1)

### US3 / F-04 Coach dashboard ordered by what needs attention
**Independent test**: trainer sees only assigned clients, tiles and chips show, rows sort safety > recommendations > overdue > on track, 500 shows Retry.
- [ ] T125 [P] [US3] (F-04) Write failing tests for `GET /clients` filters and sort, `GET /recommendations`, weekly summaries in `backend/gym-service/src/test/java/com/gym/client/ClientListResourceTest.java`
- [ ] T126 [US3] (F-04) Implement the attention-priority query and status derivation (On track, Stalled, Losing too fast, Check-in overdue, Clearance needed, Not started) in `backend/gym-service/src/main/java/com/gym/client/application/ListClientsByAttention.java`
- [ ] T127 [US3] (F-04) Implement the dashboard summary query (active, need review, overdue, on track, 7-day adherence) in `backend/gym-service/src/main/java/com/gym/client/application/DashboardSummary.java`
- [ ] T128 [US3] (F-04) Implement `ClientResource.list` and the summaries endpoint in `backend/gym-service/src/main/java/com/gym/client/api/ClientResource.java`
- [ ] T129 [US3] (F-04) Build the dashboard (tiles, weekly completion chart, clients table, "Needs your review", "Check-ins due") per `docs/UX-UI/project/web-dashboard.dc.html` with tests in `frontend/angular-gym/src/app/features/dashboard/`
- [ ] T130 [US3] (F-04) Implement the non-dismissible safety flag and empty state with "Add client" in `frontend/angular-gym/src/app/features/dashboard/safety-flag.component.ts`
- [ ] T131 [US3] Accessibility check of every US3 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us3.md`

---

## Phase 6: User Story 5 - Goals, training styles and nutrition plans (Priority: P2)

### US5 / F-16 Set a client goal from a template
**Independent test**: cut goal prefills defaults, second active goal gives 409, >1%/week needs sign-off else 422, closed goals keep history.
- [ ] T132 [P] [US5] (F-16) Write failing tests for goals and goal templates (201, 409, 422, rate warning, close) in `backend/gym-service/src/test/java/com/gym/goal/GoalResourceTest.java`
- [ ] T133 [US5] (F-16) Implement `Goal` and `GoalTemplate` aggregates with the weekly loss-rate rule in `backend/gym-service/src/main/java/com/gym/goal/domain/`
- [ ] T134 [US5] (F-16) Implement use cases and resources for goals and `/goal-templates` in `backend/gym-service/src/main/java/com/gym/goal/`
- [ ] T135 [US5] (F-16) Build the goal form with prefilled, editable defaults and the rate warning in `frontend/angular-gym/src/app/features/goals/`

### US5 / F-17 Configure training styles
**Independent test**: platform style edit gives 403, copy then edit works, reps_min>reps_max gives 422, duplicate code gives 409.
- [ ] T136 [P] [US5] (F-17) Write failing tests for `/training-styles` in `backend/gym-service/src/test/java/com/gym/training/TrainingStyleResourceTest.java`
- [ ] T137 [US5] (F-17) Implement `TrainingStyle`, copy use case and `TrainingStyleResource` in `backend/gym-service/src/main/java/com/gym/training/`
- [ ] T138 [US5] (F-17) Create a board `docs/UX-UI/project/web-training-styles.dc.html`, then build the training styles screen in `frontend/angular-gym/src/app/features/gym-settings/training-styles/`

### US5 / F-25 Calculate and start a nutrition plan
**Independent test**: 84.7 kg male, TDEE 2,797, 20% cut gives 2,238 kcal, 159 P, 62 F, 261 C; target below BMR gives 422; new plan closes the previous.
- [ ] T139 [P] [US5] (F-25) Write failing unit tests for BMR, TDEE and macro split with formula name and version in `backend/gym-service/src/test/java/com/gym/calculator/domain/NutritionTargetsTest.java`
- [ ] T140 [US5] (F-25) Implement the calculator domain and `/calculators/nutrition-targets`, `/calculators/bmr`, `/activity-levels` in `backend/gym-service/src/main/java/com/gym/calculator/`
- [ ] T141 [P] [US5] (F-25) Write failing tests for nutrition plans (201 closes previous, 409, 404 on `current`, 422 safety floor) in `backend/gym-service/src/test/java/com/gym/nutrition/NutritionPlanResourceTest.java`
- [ ] T142 [US5] (F-25) Implement the `NutritionPlan` aggregate and `NutritionPlanResource` in `backend/gym-service/src/main/java/com/gym/nutrition/`
- [ ] T143 [US5] (F-25) Build the nutrition plan calculator and plan view in `frontend/angular-gym/src/app/features/nutrition-plans/`
- [ ] T144 [P] [US5] (F-25) Build the plan header ("Cut, 20% below TDEE", targets) with an empty state in `frontend/ios-gym/GymApp/Features/Nutrition/PlanHeaderView.swift`

### US5 / F-26 Build a meal plan from templates
**Independent test**: peanut allergy blocks a peanut food (422), plan replaced atomically, over-target shows warning, deleted template leaves plan copies intact.
- [ ] T145 [P] [US5] (F-26) Write failing tests for meal plan PUT (atomic, 422 restriction) and `/meal-templates` in `backend/gym-service/src/test/java/com/gym/nutrition/MealPlanResourceTest.java`
- [ ] T146 [US5] (F-26) Implement `MealPlan`, `MealTemplate` with copy-on-use and restriction checks in `backend/gym-service/src/main/java/com/gym/nutrition/`
- [ ] T147 [US5] (F-26) Build the meal plan editor with template picker and calorie warning in `frontend/angular-gym/src/app/features/nutrition-plans/meal-plan/`
- [ ] T148 [US5] Accessibility check of every US5 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us5.md`

---

## Phase 7: User Story 4 - Check-ins, photos and progress tracking (Priority: P2)

### US4 / F-11 Record a check-in
**Independent test**: weight-only check-in (201), body fat without method gives 422, weight 500 gives 422, +4 kg gives 201 with warning, same id twice gives 409.
- [ ] T149 [P] [US4] (F-11) Write failing unit tests for validation (hard limits 20-400 kg, 2-70%, method required, hip for female Navy, soft warnings) in `backend/gym-service/src/test/java/com/gym/progress/domain/CheckInTest.java`
- [ ] T150 [P] [US4] (F-11) Write failing endpoint tests (201, 409 duplicate client id, 204 soft delete) in `backend/gym-service/src/test/java/com/gym/progress/CheckInResourceTest.java`
- [ ] T151 [US4] (F-11) Implement the append-only `CheckIn` aggregate with BMI, body fat, lean mass and formula name/version in `backend/gym-service/src/main/java/com/gym/progress/domain/CheckIn.java`
- [ ] T152 [US4] (F-11) Implement use cases, persistence and `CheckInResource` in `backend/gym-service/src/main/java/com/gym/progress/`
- [ ] T153 [P] [US4] (F-11) Build "Check-in", "Log weight" and "Measure again" flows per `docs/UX-UI/project/ios-progress.dc.html` with tests in `frontend/ios-gym/GymApp/Features/Progress/CheckInView.swift`
- [ ] T154 [P] [US4] (F-11) Build the coach check-ins tab (list and add) with tests in `frontend/angular-gym/src/app/features/clients/check-ins/`

### US4 / F-12 Upload and review progress photos
**Independent test**: request upload for "front" (201 with expiring signed link); unknown angle gives 422; unassigned staff gets 403/404; delete gives 204.
- [ ] T155 [P] [US4] (F-12) Write failing tests for `/photos` (201, 422, 403/404, audit row on staff view, 204) in `backend/gym-service/src/test/java/com/gym/progress/PhotoResourceTest.java`
- [ ] T156 [US4] (F-12) Implement the `Photo` entity, an object-storage port with a signed-link adapter, and `PhotoResource` in `backend/gym-service/src/main/java/com/gym/progress/`
- [ ] T157 [P] [US4] (F-12) Build photo capture, upload and compare (front/side/back) with tests in `frontend/ios-gym/GymApp/Features/Progress/PhotosView.swift`
- [ ] T158 [P] [US4] (F-12) Build the photo viewer on the client page with tests in `frontend/angular-gym/src/app/features/clients/photos/`

### US4 / F-13 Weight trend and goal progress (client)
**Independent test**: with check-ins, weekly average chart plus "This week" and "To goal"; with none, empty state with "Log weight".
- [ ] T159 [P] [US4] (F-13) Write failing tests for `weight-trend` and `metrics` (200, 400 bad range, same-method body fat only) in `backend/gym-service/src/test/java/com/gym/progress/WeightTrendResourceTest.java`
- [ ] T160 [US4] (F-13) Implement weekly-average and goal-distance queries in `backend/gym-service/src/main/java/com/gym/progress/application/WeightTrend.java` and `ProgressResource`
- [ ] T161 [P] [US4] (F-13) Build the Progress tab (Weight / Body fat / Strength segmented tabs, chart with text equivalents, empty state) in `frontend/ios-gym/GymApp/Features/Progress/ProgressView.swift`

### US4 / F-14 Review a client's progress (coach)
**Independent test**: client page shows weekly summary, goal card and measurements; no data for a week shows a dash; unassigned client gives 403/404; each read writes an audit row.
- [ ] T162 [P] [US4] (F-14) Write failing tests for `weekly-summaries` (dash for missing data) and audit on staff read in `backend/gym-service/src/test/java/com/gym/progress/WeeklySummaryResourceTest.java`
- [ ] T163 [US4] (F-14) Implement `WeeklySummary` query (weekly avg weight, change, calories, protein, workouts done of planned) in `backend/gym-service/src/main/java/com/gym/progress/application/WeeklySummaries.java`
- [ ] T164 [US4] (F-14) Build the client page tabs (Overview, Training, Nutrition, Check-ins, Notes), weight trend, weekly table, goal card and measurements per `docs/UX-UI/project/web-client.dc.html` in `frontend/angular-gym/src/app/features/clients/detail/`

### US4 / F-15 Weekly hard sets and estimated 1RM
**Independent test**: 3 working bench sets give chest 3.0, front delts 1.5, triceps 1.5; 80 kg x 8 gives 101.3 kg Epley; >10 reps flags low confidence.
- [ ] T165 [P] [US4] (F-15) Write failing unit tests for hard-set counting (warm-ups excluded, secondary = 0.5) and e1RM in `backend/gym-service/src/test/java/com/gym/progress/domain/VolumeAndE1rmTest.java`
- [ ] T166 [US4] (F-15) Implement the volume and e1RM domain services and endpoints `weekly-muscle-sets`, `e1rm` in `backend/gym-service/src/main/java/com/gym/progress/`
- [ ] T167 [P] [US4] (F-15) Build the Strength tab with e1RM per lift and the volume view in `frontend/ios-gym/GymApp/Features/Progress/StrengthView.swift`
- [ ] T168 [P] [US4] (F-15) Build the weekly muscle sets chart on the client page in `frontend/angular-gym/src/app/features/clients/training/`
- [ ] T169 [US4] Accessibility check of every US4 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us4.md`

---

## Phase 8: User Story 6 - Client logs food and sees the day against target (Priority: P2)

### US6 / F-27 Search, add and import foods
**Independent test**: search returns servings, restricted foods excluded, USDA down gives 500 with retry and custom entry still works, platform food edit gives 403.
- [ ] T170 [P] [US6] (F-27) Write failing tests for `/foods` search, create, USDA import (mock USDA, failure maps to 500), 403 platform edit in `backend/gym-service/src/test/java/com/gym/nutrition/FoodResourceTest.java`
- [ ] T171 [US6] (F-27) Implement the `Food` aggregate, USDA client port and adapter with a timeout and fault tolerance in `backend/gym-service/src/main/java/com/gym/nutrition/infrastructure/UsdaClient.java`
- [ ] T172 [US6] (F-27) Implement `FoodResource` in `backend/gym-service/src/main/java/com/gym/nutrition/api/FoodResource.java`
- [ ] T173 [P] [US6] (F-27) Build "Add food" with search, servings and custom food in `frontend/ios-gym/GymApp/Features/Nutrition/AddFoodView.swift`
- [ ] T174 [P] [US6] (F-27) Build "Add food" in `frontend/android-gym/app/src/main/java/com/gym/app/features/nutrition/AddFoodScreen.kt`

### US6 / F-28 Log food and see the day versus target
**Independent test**: 150 g cooked chicken gives 248 kcal and 46.5 g protein, same entry id twice gives 200 with no duplicate, quantity 0 gives 422, empty day shows "Nothing logged".
- [ ] T175 [P] [US6] (F-28) Write failing tests for food-log PUT (201/200), DELETE, quantity 422, snapshot immutability, `nutrition/days` in `backend/gym-service/src/test/java/com/gym/nutrition/FoodLogResourceTest.java`
- [ ] T176 [US6] (F-28) Implement `FoodLogEntry` with a nutrient snapshot and the day totals query (on-target rule: within 10% kcal and 90% protein) in `backend/gym-service/src/main/java/com/gym/nutrition/`
- [ ] T177 [P] [US6] (F-28) Build the Nutrition tab (week strip, kcal left, macro bars, meals, "Add food") per `ios-nutrition.dc.html` in `frontend/ios-gym/GymApp/Features/Nutrition/NutritionView.swift`
- [ ] T178 [P] [US6] (F-28) Build the Nutrition screen per `android-nutrition.dc.html` in `frontend/android-gym/app/src/main/java/com/gym/app/features/nutrition/NutritionScreen.kt`
- [ ] T179 [P] [US6] (F-28) Add offline food logging via the sync queue on both mobile apps in `frontend/ios-gym/GymApp/Features/Nutrition/FoodLogSync.swift` and `frontend/android-gym/app/src/main/java/com/gym/app/features/nutrition/FoodLogSyncWorker.kt`
- [ ] T180 [US6] Accessibility check of every US6 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us6.md`

---

## Phase 9: User Story 7 - Health notes: injuries, allergies and supplements (Priority: P2)

### US7 / F-09 Record and track injuries
**Independent test**: record "left shoulder, recovering" (201), exercise library flags contraindicated items, resolve returns 200, unknown body part gives 422.
- [ ] T181 [P] [US7] (F-09) Build the health notes and injury form on the client page with tests in `frontend/angular-gym/src/app/features/clients/injuries/`
- [ ] T182 [P] [US7] (F-09) Build the injury list and add/resolve form with tests in `frontend/ios-gym/GymApp/Features/Health/InjuriesView.swift`

### US7 / F-10 Manage allergies and dietary restrictions
**Independent test**: add "peanut allergy" (201) and peanut foods vanish from search; remove (204) lifts the filter; other client's id gives 404.
- [ ] T183 [P] [US7] (F-10) Write failing tests for `/restrictions` (201, 204, 404) in `backend/gym-service/src/test/java/com/gym/client/RestrictionResourceTest.java`
- [ ] T184 [US7] (F-10) Implement `Restriction` entity, use cases and `RestrictionResource` in `backend/gym-service/src/main/java/com/gym/client/`
- [ ] T185 [P] [US7] (F-10) Build the restrictions panel with tests in `frontend/angular-gym/src/app/features/clients/restrictions/`
- [ ] T186 [P] [US7] (F-10) Build the restrictions screen with tests in `frontend/ios-gym/GymApp/Features/Health/RestrictionsView.swift`

### US7 / F-29 Manage supplements
**Independent test**: add creatine with dose and unit (201), missing unit gives 422, stop keeps history, no app-made dosing advice shown.
- [ ] T187 [P] [US7] (F-29) Write failing tests for `/supplements` and client supplements in `backend/gym-service/src/test/java/com/gym/nutrition/SupplementResourceTest.java`
- [ ] T188 [US7] (F-29) Implement the supplement entities, use cases and resources in `backend/gym-service/src/main/java/com/gym/nutrition/`
- [ ] T189 [US7] (F-29) Build the supplements panel (no recommended dose text) in `frontend/angular-gym/src/app/features/clients/supplements/`
- [ ] T190 [US7] Accessibility check of every US7 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us7.md`

---

## Phase 10: User Story 8 - Recommendations and rules the coach decides on (Priority: P3)

### US8 / F-30 Review the recommendation inbox
**Independent test**: items show client, rule, explanation, trigger inputs, options; cooldown prevents duplicates; empty state says "Nothing needs your review".
- [ ] T191 [P] [US8] (F-30) Write failing tests for recommendation list, status filter, cooldown in `backend/gym-service/src/test/java/com/gym/rules/RecommendationResourceTest.java`
- [ ] T192 [US8] (F-30) Implement `Recommendation` aggregate and read endpoints in `backend/gym-service/src/main/java/com/gym/rules/`
- [ ] T193 [US8] (F-30) Build the "Needs your review" inbox and the client pending card in `frontend/angular-gym/src/app/features/recommendations/`

### US8 / F-31 Approve, edit or dismiss a recommendation
**Independent test**: approve "lower calories 150" creates a plan 2,238 to 2,088 kcal, below-BMR gives 422, decided twice gives 409, client gets 403.
- [ ] T194 [P] [US8] (F-31) Write failing tests for `POST .../decision` (200, 409, 422, 403, audit of decider) in `backend/gym-service/src/test/java/com/gym/rules/DecisionResourceTest.java`
- [ ] T195 [US8] (F-31) Implement `DecideRecommendation` that creates the new nutrition plan and a client notification in `backend/gym-service/src/main/java/com/gym/rules/application/DecideRecommendation.java`
- [ ] T196 [US8] (F-31) Build approve, edit and dismiss actions ("Approve and send to Chris") in `frontend/angular-gym/src/app/features/recommendations/decision/`

### US8 / F-32 Configure rules and run them
**Independent test**: platform rule edit gives 403, clone then edit works, invalid condition gives 422, evaluate returns matches with inputs, a safety match blocks instead of suggesting.
- [ ] T197 [P] [US8] (F-32) Write failing tests for `/rules`, clone, `evaluate`, `rule-evaluations` in `backend/gym-service/src/test/java/com/gym/rules/RuleResourceTest.java`
- [ ] T198 [US8] (F-32) Implement the `Rule` aggregate, a condition parser and validator, and the evaluation engine with history in `backend/gym-service/src/main/java/com/gym/rules/domain/`
- [ ] T199 [US8] (F-32) Implement `RuleResource` and evaluation use case in `backend/gym-service/src/main/java/com/gym/rules/`
- [ ] T200 [US8] (F-32) Create the board `docs/UX-UI/project/web-rules.dc.html`, then build the rules configuration screen in `frontend/angular-gym/src/app/features/gym-settings/rules/`
- [ ] T201 [US8] Accessibility check of every US8 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us8.md`

---

## Phase 11: User Story 9 - Privacy, consent, audit and calculators (Priority: P3)

### US9 / F-33 Record consents
**Independent test**: a decision is stored with policy version and time, withdrawal adds a row and disables photos, unknown policy version gives 422.
- [ ] T202 [P] [US9] (F-33) Write failing tests for `/consents` in `backend/gym-service/src/test/java/com/gym/compliance/ConsentResourceTest.java`
- [ ] T203 [US9] (F-33) Implement the append-only `Consent` entity, use case, resource, and the photo-feature gate in `backend/gym-service/src/main/java/com/gym/compliance/`
- [ ] T204 [P] [US9] (F-33) Create the board `docs/UX-UI/project/ios-consents.dc.html`, then build the consents screen in `frontend/ios-gym/GymApp/Features/Privacy/ConsentsView.swift`
- [ ] T205 [P] [US9] (F-33) Build the consents screen in `frontend/android-gym/app/src/main/java/com/gym/app/features/privacy/ConsentsScreen.kt`

### US9 / F-34 Request data export or erasure
**Independent test**: erasure request returns 201 "received", admin moves it through statuses, completion removes client-owned rows and leaves an audit entry, a client sees only their own.
- [ ] T206 [P] [US9] (F-34) Write failing tests for `/data-requests` (201, 200 status moves, own-only, erasure result) in `backend/gym-service/src/test/java/com/gym/compliance/DataRequestResourceTest.java`
- [ ] T207 [US9] (F-34) Implement `DataRequest`, status flow, and erasure by client key in `backend/gym-service/src/main/java/com/gym/compliance/`
- [ ] T208 [P] [US9] (F-34) Write failing tests for the data export job (archive of client-owned rows, signed link expiring in 15 minutes, own-only) in `backend/gym-service/src/test/java/com/gym/compliance/DataExportTest.java`
- [ ] T209 [US9] (F-34) Implement the asynchronous export job, `data_exports` persistence and `GET .../data-requests/{request_id}/export` in `backend/gym-service/src/main/java/com/gym/compliance/application/ExportClientData.java` and `.../api/DataRequestResource.java`
- [ ] T210 [P] [US9] (F-34) Add the export download action to the request screens in `frontend/ios-gym/GymApp/Features/Privacy/DataRequestsView.swift` and `frontend/android-gym/app/src/main/java/com/gym/app/features/privacy/DataRequestsScreen.kt`
- [ ] T211 [P] [US9] (F-34) Build the request and status screen in `frontend/ios-gym/GymApp/Features/Privacy/DataRequestsView.swift`
- [ ] T212 [P] [US9] (F-34) Build the request and status screen in `frontend/android-gym/app/src/main/java/com/gym/app/features/privacy/DataRequestsScreen.kt`
- [ ] T213 [US9] (F-34) Build the admin processing screen in `frontend/angular-gym/src/app/features/gym-settings/data-requests/`

### US9 / F-35 Read the audit log
**Independent test**: a trainer read produces a row with who/what/when, platform support needs a reason, trainer and client get 403, no update or delete route exists.
- [ ] T214 [P] [US9] (F-35) Write failing tests for `GET /audit-log` (200 paged, 400, 403, no mutating routes) in `backend/gym-service/src/test/java/com/gym/compliance/AuditLogResourceTest.java`
- [ ] T215 [US9] (F-35) Implement the audit log query and `AuditLogResource` in `backend/gym-service/src/main/java/com/gym/compliance/api/AuditLogResource.java`
- [ ] T216 [US9] (F-35) Create the board `docs/UX-UI/project/web-audit-log.dc.html`, then build the audit log screen in `frontend/angular-gym/src/app/features/gym-settings/audit-log/`

### US9 / F-36 Use calculators
**Independent test**: Navy body fat 18.5% (male, 178 cm, waist 88.6, neck 39.0), Epley 101.3 and Brzycki 99.3 for 80 x 8, Mifflin BMR 1,804, female without hip gives 422, nothing stored.
- [ ] T217 [P] [US9] (F-36) Write failing unit tests with the sample values above in `backend/gym-service/src/test/java/com/gym/calculator/domain/CalculatorsTest.java`
- [ ] T218 [US9] (F-36) Implement `NavyBodyFat` and `E1rm` and the `/calculators/navy-body-fat` and `/calculators/e1rm` endpoints (stateless, with formula code and version); reuse the BMR calculator and its endpoint from F-25 in `backend/gym-service/src/main/java/com/gym/calculator/`
- [ ] T219 [US9] (F-36) Build the calculators page in `frontend/angular-gym/src/app/features/calculators/`
- [ ] T220 [US9] Accessibility check of every US9 screen (contrast, focus order, screen reader labels, 44 pt / 48 dp targets) and fix findings; record in `docs/qa/a11y-us9.md`

---

## Phase 12: Polish and cross-cutting

- [ ] T221 [P] Add a cross-gym isolation test suite that hits every endpoint with another gym's ids and expects 404 in `backend/gym-service/src/test/java/com/gym/CrossGymIsolationTest.java`
- [ ] T222 [P] Add a test that no endpoint returns 500 internals, only a generic body with a trace id, in `backend/gym-service/src/test/java/com/gym/ErrorBodyTest.java`
- [ ] T223 [P] Run an accessibility pass (WCAG 2.1 AA, contrast, 44 pt / 48 dp touch targets, screen reader text for charts and rings) on all three frontends and fix findings, report in `docs/qa/a11y-report.md`
- [ ] T224 [P] Verify every screen has loading, empty, error and success states and checks against the boards, report in `docs/qa/states-report.md`
- [ ] T225 [P] Run a security review (OWASP top 10, input validation, secrets, log scrubbing) and record results in `docs/qa/security-report.md`
- [ ] T226 [P] Add Karma/Jasmine integration tests for the coach flow (create client, assign program, approve a recommendation) using TestBed and HttpTestingController in `frontend/angular-gym/src/app/features/coach-flow.integration.spec.ts` (do not use Playwright)
- [ ] T227 [P] Add UI tests for the client flow (Today, log workout offline, log food) in `frontend/ios-gym/GymApp/GymAppUITests/` and `frontend/android-gym/app/src/androidTest/`
- [ ] T228 [P] Write `README.md` for `backend/gym-service/`, `frontend/angular-gym/`, `frontend/ios-gym/`, `frontend/android-gym/` with build, test and run steps
- [ ] T229 Validate with a full run of the independent tests of every story and confirm coverage is at least 80% for domain and application layers

---
- [ ] T230 [P] Add a test that every staff read endpoint under `/clients/{client_id}/...` writes an audit row in `backend/gym-service/src/test/java/com/gym/compliance/AuditCoverageTest.java` (FR-021)
- [ ] T231 [P] Add backend scenario tests for quickstart flows 1 to 6 as `@QuarkusTest` in `backend/gym-service/src/test/java/com/gym/scenarios/QuickstartScenariosTest.java`
- [ ] T232 [P] Add the Gatling load test (p95 reads under 300 ms, writes under 500 ms) in `backend/gym-service/src/gatling/` and first-screen timing UI tests on iOS and Android (SC-007)
- [ ] T233 Run a small pilot with first-time clients logging a first weight or workout without help and record the rate in `docs/qa/usability-pilot.md` (SC-010)

- [ ] T234 Connect real iPhone push: add the Push Notifications capability and `aps-environment` entitlement, an APNs key, and use it in the backend `PushGateway` adapter in `frontend/ios-gym/GymApp/` and `backend/gym-service/src/main/java/com/gym/compliance/infrastructure/` (needs Apple developer credentials; the app already requests permission and registers the token)
- [ ] T235 Connect real Android push: add Firebase Cloud Messaging with a `google-services.json`, a `FirebaseMessagingService` that calls `DeviceRegistrar.register(token)` in `frontend/android-gym/app/src/main/java/com/gym/app/core/push/`, and an FCM key for the backend `PushGateway` adapter (needs a Firebase project)

---

## Dependencies and order

- Phase 1 (Setup) then Phase 2 (Foundational) block every story. Foundational now includes the dev identity provider, notifications, the injury backend and the design boards.
- **US1** is the base. US2 to US9 need it.
- **US2** needs the injury backend (Foundational) for exercise filtering and clearance from US1.
- **US3** needs US1; its recommendation and overdue chips fill in as US5, US4 and US8 arrive.
- **US5 (goals, plans) comes before US4 (progress)** because "To goal" and the coach goal card need goals (F-16).
- US-25 builds the BMR calculator; US9 (F-36) only adds Navy and e1RM and the calculators page.
- **US6** needs US5 (plan and targets) and US7 (restrictions, F-10).
- **US8** needs US4 and US5. Photo consent (F-33, US9) gates photos in US4 (F-12): treat consent as granted in dev until US9 ships.
- A screen is only started after its design board exists (constitution VIII).
- Within a story: failing test, domain, application, API, then clients (web, iOS, Android in parallel). On iOS and Android, write the XCTest or JUnit test before the view model.
- Story labels `US1..US9` are spec.md stories; `F-xx` are the FEATURE.md stories they contain.

## Parallel examples

- Setup and Foundational [P] tasks (lint, CI, tokens, shells, boards, notifications per platform) run across backend, Angular, iOS and Android together.
- US2 workout logging (F-23): backend test, iOS screen and Android screen start together.
- US3 and US1 can run in parallel once the client list endpoint exists.
- US6 and US5 can run in parallel after US1; the design boards can be drawn while backend foundations are built.

## Implementation strategy

- **MVP = Setup + Foundational + US1 + US2 + US3** (all P1).
- Then P2 in this order: US5 goals and plans, US4 progress, US6 food logging, US7 health notes. Then P3: US8, US9.
- Validate each story with its independent test (spec.md, quickstart.md) and its accessibility check before starting the next.
