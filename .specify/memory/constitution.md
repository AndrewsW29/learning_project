<!--
Sync Impact Report
- Version change: 1.2.0 → 1.3.0 (2026-12-13)
- Modified principles: I (frontend folder names), II (single service with context packages
  allowed), IV (no Playwright for Angular)
- Added sections: none. Removed sections: none
- Reason: record decisions already taken in specs/001-gym-instructor-platform/plan.md
  (Complexity Tracking) so the plan and the constitution no longer disagree
- Templates: plan, spec and tasks templates need no change
- 1.2.0 (2026-12-12): Version change: 1.1.0 → 1.2.0
- Modified principles: none renamed
- Added principles: VIII. User Experience & Design System
- Added sections: UX & Design Standards (tokens, type, components, platform adaptation, a11y);
  Source-of-Truth entry for docs/UX-UI/project now names the board files
- Removed sections: none
- 1.1.0 (2026-12-12): Source-of-Truth Documents section added
- 1.0.0 (2026-12-12): initial ratification
- Removed sections: none
- Follow-up TODOs: none. Deferred (not constitution content): scaffolding backend microservices
  and frontend projects; see Next Actions in the command summary.
-->
# Gym Instructor Constitution

## Core Principles

### I. Monorepo Layout (NON-NEGOTIABLE)
The repository MUST keep this top-level structure:
- `backend/` holds every microservice, one independently buildable Maven/Gradle module per service.
- `frontend/` holds one folder per client project: `frontend/android-gym`,
  `frontend/angular-gym`, `frontend/ios-gym`. Each project MUST build, test and start on its own, with no build-time
  dependency on another frontend project.
- `docs/` holds the database schema, OpenAPI contract, research and UX/UI designs.
Clients and services communicate only through the published API contract.
Rationale: independent start and release of each app and service.

### II. Domain-Driven Design
Each bounded context MUST be taken from the domain model in `docs/research` and
`docs/database`. A microservice SHOULD map to one bounded context. A single service MAY hold
several contexts only when each context lives in its own package tree
(`com.gym.<context>.{domain,application,infrastructure,api}`) and an automated architecture test
(ArchUnit) enforces the layer rules, so a context can be extracted later. Code MUST use the ubiquitous language of its context and be
organized in layers: `domain` (entities, value objects, aggregates, domain events, repository
interfaces), `application` (use cases), `infrastructure` (persistence, messaging, clients) and
`api` (REST resources). The domain layer MUST NOT depend on Quarkus, JPA, JSON or any other
framework. Aggregates are the only unit of consistency; services MUST NOT read or write another
service's tables, and cross-context communication uses APIs or events.
Rationale: keeps business rules isolated, testable and aligned with the gym domain.

### III. Test-Driven Development (NON-NEGOTIABLE)
Red-Green-Refactor is mandatory for all production code: a failing test MUST exist before the
implementation. Domain and application logic MUST be covered by fast unit tests (JUnit 5, no
container start). Each REST endpoint, repository and inter-service contract MUST have integration
tests (`@QuarkusTest`, Testcontainers with PostgreSQL 16). Frontends MUST have unit tests for
logic and state. A change without tests is not mergeable. Coverage MUST NOT drop on changed code
and MUST be at least 80% for domain and application layers.

### IV. Clean Code
Names MUST reveal intent. Functions MUST do one thing and stay short. Comments explain why, never
what. No dead code, commented-out code or magic numbers. Errors are handled with explicit domain
exceptions or result types, never by swallowing them or returning null. Formatting and static
analysis (Checkstyle/Spotless for Java; ESLint/Prettier for Angular; ktlint/detekt for Android;
SwiftLint for iOS) MUST pass in CI. Angular tests MUST NOT use Playwright; use Karma and
Jasmine with Angular TestBed and `HttpTestingController`.

### V. SOLID
Classes and modules MUST have a single responsibility, depend on abstractions (ports) instead of
implementations, be extended without modification, and honor substitutability of their
contracts. Interfaces MUST be small and client-specific. Dependencies are injected (CDI in
Quarkus); static singletons and service locators are forbidden.

### VI. DRY
Each piece of knowledge MUST have a single authoritative source. The OpenAPI contract in
`docs/swagger/openapi.yaml` is the source of truth for the API; DTOs and clients SHOULD be generated
or validated against it. Shared behavior is extracted only after it is duplicated and truly the
same concept; services MUST NOT share domain code through a common "domain" library (a small
technical kernel for cross-cutting utilities is allowed). Rationale: avoids coupling bounded
contexts for the sake of removing duplication.

### VII. Security & Multi-Tenancy
The platform is multi-gym. Every request MUST be authenticated (OIDC/JWT) and authorized, and
data access MUST be scoped to the gym, consistent with the row-level security in
`docs/database/schema.sql`. Secrets MUST come from configuration or a secret store, never from
source. Input MUST be validated at the API boundary. Health and personal data MUST NOT appear in logs.

### VIII. User Experience & Design System
Every screen MUST follow the design language in `docs/UX-UI/project/` (`Main.dc.html` is the
design-language board; `canvas.json` indexes all boards). One iOS-inspired visual system is
shared by web, iOS and Android: the look does not change per platform, only navigation and
interaction patterns do (see UX & Design Standards). A new screen MUST have a board in
`docs/UX-UI/project/` before it is implemented. Colors, type sizes and radii MUST come from
shared design tokens, never from hard-coded values in feature code. Every screen MUST define
loading, empty, error and success states. Accessibility (WCAG 2.1 AA) is not optional.
Rationale: a consistent, accessible experience for clients on phones and coaches on the web.

## UX & Design Standards

Values below come from `docs/UX-UI/project/Main.dc.html`; if they differ, the board wins.

**Color tokens.** Accent `#0A6CE0`; label `#111114`; secondary text `#5C5C61`; background
`#F2F2F7`; card `#FFFFFF`; separator `#D9D9DE`. Status fills: on track `#34C759`, attention
`#FF9F0A`, safety `#FF453A`. Macros: protein `#0A6CE0`, carbs `#E8A200`, fat `#1BA39C`.
- Bright fills MUST be used only for rings, bars and dots. Status text MUST use the darker
  pairs: `#17692F` on `#E3F4E8` (on track), `#9A4A00` on `#FFF1DB` (attention), `#B3261E` on
  `#FDE4E2` (safety), `#0859BB` on `#E6F0FC` (info). Text contrast MUST be at least 4.5:1.
- Color MUST NOT be the only carrier of meaning; pair it with text or an icon.

**Typography.** San Francisco on Apple devices, Inter elsewhere, system-ui as fallback.
Scale (size / line height): large title 34/41 bold; title 22/28 semibold; headline 17/22
semibold; body and list rows 17/22 regular; subhead and secondary text 15/20; footnote, units
and captions 13/18. Numbers in tables and set logs MUST use tabular figures.

**Shape and layout.** Radius: cards 16, rows and buttons 12, chips fully rounded. Surfaces are
grouped light cards on the `#F2F2F7` background. Touch targets MUST be at least 44x44 pt
(48 dp on Android).

**Components.** Reuse the board components: primary and secondary buttons, segmented
metric tabs (weight, body fat, strength), status chips (On track, Stalled, Clearance needed),
and progress rings. A ring MUST always be paired with one clear number and never stand alone
(for example, "956 of 2,238 kcal"). Workout logging uses the set table (SET, PREVIOUS, KG,
REPS, RPE) with a rest timer offering -15, +15 and Skip.

**Platform adaptation.** Only these differ between platforms:
- iOS: tab bar with four tabs (Today, Train, Eat, Progress), large titles, full-width blue main
  button on the card, chevron and edge-swipe back, page sheets with a grabber.
- Android: top app bar with bottom navigation, extended floating action button, system back
  gesture, modal bottom sheets.
- Web (coach workspace): left sidebar (Dashboard, Clients, Programs, Nutrition plans, Exercise
  library, Gym settings) with search on top, main action at the top right, breadcrumb above the
  title, side panels or dialogs.

**Content and tone.** Copy is short, plain and second-person. Dashboards surface what needs
action first (clients to review, safety flags, overdue check-ins). Safety flags MUST be
visible without interaction and MUST NOT be dismissed silently.

**Accessibility.** Visible focus (2px accent outline, 2px offset) on every interactive web
element; full keyboard navigation on web; labels for screen readers (VoiceOver, TalkBack) on
all controls and charts; support dynamic type and honor reduced-motion settings.

**Review gate.** Each UI pull request MUST attach screenshots per platform and state, and a
reviewer MUST confirm it matches the board.

## Source-of-Truth Documents

Specs, plans and code MUST be derived from, and stay consistent with, these folders. When a
document and the code disagree, the document wins until it is amended through a pull request.
- `docs/research/`: what the software is going to do. Modules, domain concepts, training styles,
  diets and business rules. Use it to define bounded contexts and the ubiquitous language.
- `docs/swagger/`: the endpoint contract (`openapi.yaml`). Every REST resource MUST match it, and
  every endpoint change MUST update it first.
- `docs/database/`: the database structure (`schema.sql`, `sample_data.sql`). Migrations MUST
  match it, and structure changes MUST update it first.
- `docs/UX-UI/project/`: the screen designs for web, iOS and Android. `Main.dc.html` is the
  design language; `web-*.dc.html`, `ios-*.dc.html` and `android-*.dc.html` are the screens;
  `canvas.json` indexes them. Frontend projects MUST follow them.

## Repository Layout & Technology Constraints

- Backend language: Java 21 (records, sealed types, pattern matching and virtual threads are
  encouraged where they simplify code).
- Backend framework: Quarkus, always the latest stable release at the time a service is created;
  upgrades to new stable releases MUST be applied within one minor cycle. All services in the
  repository SHOULD converge on the same Quarkus version.
- Persistence: PostgreSQL 16 with Flyway migrations; schema changes MUST be versioned and
  traceable to `docs/database`.
- API: REST over HTTP described by OpenAPI 3; breaking changes need a new API version.
- Observability: structured logs, health/readiness endpoints, metrics and tracing (OpenTelemetry)
  in every service.
- Packaging: each service ships as a container image with its own build and configuration.
- Frontend: Angular (latest stable) for web, Kotlin for Android, Swift for iOS, each following
  the designs in `docs/UX-UI`.

## Development Workflow & Quality Gates

- Work follows the Spec Kit flow: specify → plan → tasks → implement.
- Every pull request MUST be reviewed, pass build, tests, linting and static analysis, and be
  checked against this constitution.
- Tests are written before implementation and committed in the same pull request as the code.
- Commits use Conventional Commits; branches are short-lived.
- Any deviation from a principle MUST be recorded in the plan's complexity section with a
  justification and a simpler alternative that was rejected.

## Governance

This constitution supersedes other practices. Amendments require a pull request describing the
change and rationale, approval by the project maintainers, and a migration plan for existing
code affected. Versioning follows semantic versioning: MAJOR for removed or redefined principles,
MINOR for added principles or materially expanded guidance, PATCH for clarifications. Compliance
is reviewed in every pull request and at the end of each plan's design phase.

**Version**: 1.3.0 | **Ratified**: 2026-12-12 | **Last Amended**: 2026-12-13
