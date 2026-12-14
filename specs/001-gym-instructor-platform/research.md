# Research: Gym Instructor Platform

All Technical Context unknowns are resolved below.

| # | Topic | Decision | Rationale | Alternatives considered |
|---|---|---|---|---|
| 1 | Quarkus version | Latest stable at scaffold time, taken from code.quarkus.io; record the version in `backend/gym-service/gradle.properties` | Constitution requires latest stable; I could not confirm the current number from here | Pinning a version now: rejected, may already be stale |
| 2 | Build tool | Gradle with Kotlin DSL and Java toolchain 21 | User request; reproducible toolchain | Maven: not requested |
| 3 | Service shape | One service, package-per-context, ArchUnit boundaries | User request for a single microservice; keeps extraction possible | 9 services (too heavy); flat packages (no boundaries) |
| 4 | Tenant isolation | JWT carries user; per-request `SET LOCAL app.current_gym_id`; RLS policies from `schema.sql`; app-level checks too | Matches `docs/database/schema.sql`; defence in depth | App-only filtering (single point of failure) |
| 5 | Authentication | OIDC provider (Keycloak in dev) issuing JWTs; roles resolved from memberships per gym | Standard, supports mobile and web | Custom login (more security work) |
| 6 | Offline sync | `PUT` with client UUID for sessions, sets and food entries; client queue replays in order; 200 on replay | Contract already defines it | Last-write-wins sync engine (overkill) |
| 7 | Photos | Signed upload and view links to S3-compatible storage, short expiry | Contract and privacy need; no photo bytes through the service | Store in DB (heavy) |
| 8 | Public food data | USDA client behind a port with timeout, retry and circuit breaker; failures map to 500 per spec | Keeps domain clean; custom entry still works | Calling from the apps (leaks keys) |
| 9 | Rules engine | Rule conditions as validated JSON documents evaluated by a small in-house evaluator | Matches `rules` table; thresholds editable per gym | Embedded rules engine (heavy) |
| 10 | Calculators | Pure domain functions with formula code and version (Navy, Mifflin-St Jeor, Epley, Brzycki) | Stateless and unit-testable with sample values | External library (opaque versions) |
| 11 | API clients | Generate DTOs/clients from `openapi.yaml` and contract-test the backend against it | Principle VI (DRY) | Hand-written DTOs (drift) |
| 12 | Angular | Latest stable, standalone components, signals, Tailwind with shared tokens | Existing project uses Angular and Tailwind | NgModules (legacy) |
| 13 | iOS | SwiftUI, async/await, Keychain, SwiftData or SQLite for queue | Matches boards and tab bar design | UIKit (more code) |
| 14 | Android | Compose, Hilt, Retrofit, Room, WorkManager | Standard modern stack; offline queue via WorkManager | XML views (legacy) |
| 15 | Observability | JSON logs with scrubbing, health/readiness, Micrometer metrics, OpenTelemetry traces | Constitution requirement | Logs only |
| 16 | Open item: 500 in contract | Add shared `ServerError` response to `openapi.yaml` | Spec requires 500 behavior | Leave undocumented |
| 17 | Open item: food logging | Clients log their own food (assumption in spec) | Contract has client `PUT food-log` | Coach-only logging |
| 18 | Notifications (US-09, US-31) | In-app notification records in the service plus push through APNs (iOS) and FCM (Android) behind a `Notifier` port; email only for staff invitations | Spec says coach and client are "notified" but names no channel; a port keeps the channel swappable | Email only (slow for coaches); no push in v1 (misses US-31 intent) |
| 19 | Data export (FR-020, US-34) | Asynchronous export job writes a JSON archive of the client's rows to private storage; client downloads it through a short-lived signed link | Matches the data-request status flow (received, in progress, completed) | Synchronous export (times out on large histories) |
| 20 | Dev identity provider | Keycloak with an imported realm file `backend/keycloak/gym-realm.json` (roles, test users per role, two gyms) and a generated local test key for JWT checks in tests | Needed for sign-in on all three apps and for cross-gym tests | Hard-coded tokens (cannot test real flows) |
| 21 | Link and tolerance values | Signed photo links expire in 5 minutes; export links in 15 minutes; meal-plan calorie tolerance defaults to 10% per gym setting; retry on 429 uses `Retry-After` | Gives the spec's "short-lived", "tolerance" and "retry" wording concrete defaults | Leaving values open |
| 22 | Performance verification | Gatling load test for the main reads and writes on the backend; cold-start and first-screen timing checks in iOS and Android UI tests; SC-007 measured on a mid-range device | Backs SC-007 and the plan's p95 goals with a repeatable check | Manual spot checks |
| 23 | Offline stores | iOS: SwiftData; Android: Room; both keep an ordered outbox of idempotent `PUT`s | Resolves the open "SwiftData/SQLite" wording in the plan | SQLite wrappers (more code) |
| 24 | Story order | Move the injury backend (US-09) ahead of the training stories and goals (US-16) ahead of progress, as plan-level sequencing: Foundational then US1, injuries, US2, US3, then goals, US4 | The spec's priorities conflict with real dependencies (US2 needs injuries, US4 needs goals) | Stubs and later rework |
