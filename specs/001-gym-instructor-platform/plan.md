# Implementation Plan: Gym Instructor Platform

**Branch**: `001-gym-instructor-platform` | **Date**: 2026-12-12 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/001-gym-instructor-platform/spec.md`

## Summary

A multi-gym platform: one Quarkus backend microservice (Java 21, Gradle) exposing the REST contract in `docs/swagger/openapi.yaml` on PostgreSQL 16 with row-level tenant isolation, plus three clients: an Angular coach workspace and native iOS (SwiftUI) and Android (Compose) client apps. The backend is one deployable organised as bounded-context packages (see Complexity Tracking). Clients work offline for workout and food logging through idempotent `PUT`s with client-generated UUIDs.

## Technical Context

**Language/Version**: Java 21 (backend); TypeScript 5.x strict (Angular); Swift 5.9+ (iOS 17+); Kotlin 2.x (Android, minSdk 26)

**Primary Dependencies**: Quarkus latest stable at scaffold time (rest-jackson, hibernate-orm-panache, flyway, smallrye-jwt/oidc, smallrye-openapi, smallrye-fault-tolerance, hibernate-validator, micrometer + OpenTelemetry); Angular latest stable with Tailwind and RxJS signals; SwiftUI and URLSession; Jetpack Compose, Hilt, Retrofit, Room, WorkManager

**Notifications**: in-app records plus APNs and FCM push behind a `Notifier` port (research #18)

**Storage**: PostgreSQL 16 (schema in `docs/database/schema.sql`, Flyway migrations); S3-compatible object storage for photos (signed links); device-local store on iOS (SwiftData) and Android (Room) for the offline queue

**Testing**: JUnit 5, AssertJ, REST Assured, `@QuarkusTest` with Testcontainers PostgreSQL 16, ArchUnit, JaCoCo (80% on domain and application); Karma and Jasmine with Angular TestBed and HttpTestingController (Angular; no Playwright); XCTest and XCUITest (iOS); JUnit, Compose UI tests and Espresso (Android)

**Target Platform**: Linux container (backend); evergreen browsers (web); iOS 17+; Android 8+ (API 26+)

**Project Type**: web-service + web app + two mobile apps (monorepo)

**Performance Goals**: p95 under 300 ms for reads and 500 ms for writes at 500 concurrent users per gym fleet; first useful screen under 2 s on mobile (SC-007)

**Constraints**: offline workout and food logging with ordered, idempotent sync; tenant isolation enforced in the database; no health data in logs; WCAG 2.1 AA; 44 pt / 48 dp touch targets

**Scale/Scope**: about 200 gyms, 50k clients, 70 REST paths, 47 tables, 36 stories, about 40 screens across 3 apps

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-checked after Phase 1 design.*

| Principle | Status | Note |
|---|---|---|
| I. Monorepo layout | PASS with deviation | `backend/`, `frontend/`, `docs/` kept. Frontend folders are `angular-gym`, `ios-gym`, `android-gym` (user choice) instead of `android/angular/ios`. Recorded below. |
| II. DDD, one context per microservice | DEVIATION | User asked for a single microservice. Contexts live as isolated packages. Recorded below. |
| III. TDD | PASS | Tests-first tasks in every story; coverage gates configured. |
| IV. Clean code | PASS | Spotless, Checkstyle, ESLint, ktlint, detekt, SwiftLint in CI. |
| V. SOLID | PASS | Ports in `domain`/`application`, CDI injection. |
| VI. DRY | PASS | OpenAPI is the source for DTOs and clients (generated or contract-tested). |
| VII. Security and tenancy | PASS | OIDC/JWT, RLS via `app.current_gym_id`, validation at the boundary, log scrubbing. |
| VIII. UX and design system | PASS | Boards exist for the core screens; tasks create missing boards first. |

Post-design re-check: PASS, same two recorded deviations.

## Project Structure

### Documentation (this feature)

```text
specs/001-gym-instructor-platform/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── README.md
├── checklists/requirements.md
├── spec.md
└── tasks.md
```

### Source Code (repository root)

```text
backend/
└── gym-service/
    ├── build.gradle.kts
    ├── settings.gradle.kts
    ├── src/main/java/com/gym/
    │   ├── identity/      # users, gyms, memberships
    │   ├── client/        # profiles, assignments, screenings, injuries, restrictions
    │   ├── progress/      # check-ins, photos, trends, summaries
    │   ├── goal/          # goals, goal templates
    │   ├── training/      # exercises, programs, sessions, sets, styles
    │   ├── nutrition/     # plans, meal plans, foods, food log, supplements
    │   ├── rules/         # rules, evaluations, recommendations
    │   ├── compliance/    # consents, data requests, audit log
    │   ├── calculator/    # stateless calculators
    │   └── shared/        # technical kernel: tenancy, errors, paging, rate limit
    │       (each context: domain/ application/ infrastructure/ api/)
    ├── src/main/resources/db/migration/
    └── src/test/java/com/gym/

frontend/
├── angular-gym/src/app/{core,shared,layout,features}/
├── ios-gym/GymApp/{App,Core,DesignSystem,Features}/
└── android-gym/app/src/main/java/com/gym/app/{core,designsystem,features}/

docs/{research,database,swagger,UX-UI}/
```

**Structure Decision**: Option 2 plus mobile: one backend module with context packages, three independent frontend projects. Existing sample code in `frontend/ios-gym/BankMobile` and `sale` is reviewed before removal (task T001).

## Complexity Tracking

| Violation | Why Needed | Simpler Alternative Rejected Because |
|-----------|------------|-------------------------------------|
| One microservice holds 9 bounded contexts (Principle II says one per service) | The request is a single backend microservice; the API shares one database schema with cross-context foreign keys and RLS | Nine services would multiply deployment, auth and transaction work for a first release. Mitigation: ArchUnit forbids cross-context access to `domain` and `infrastructure`; contexts talk through application interfaces or events so each can be extracted later |
| Frontend folder names `angular-gym`, `ios-gym`, `android-gym` differ from Principle I | Requested by the user and already present in the repo | Renaming existing folders adds churn; amend the constitution to the new names in a follow-up PR |
| Constitution not yet amended for the folder names and the single-service decision | Both deviations are recorded here but the constitution still says otherwise | Leaving them only in the plan causes repeat findings. Follow-up: amend the constitution to version 1.3.0 (folder names, single service with context packages) and add "no Playwright for Angular" |

## Delivery sequencing (plan level)

Dependencies override the spec priorities where they conflict: Foundational, then US1, then the injury backend (US-09), then US2 and US3, then goals (US-16), then US4. The rest follows the spec order. Screens without a design board get a board task first (constitution VIII); this covers PAR-Q+, injuries, restrictions, photos, profile, clients, goals, exercise library, supplements, recommendations, calculators, nutrition and meal plans, and data requests.
