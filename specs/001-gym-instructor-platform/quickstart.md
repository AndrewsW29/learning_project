# Quickstart: validation scenarios

Prerequisites: JDK 21, Docker, Node (LTS), Xcode 15+ (iOS), Android Studio (Android).

## 1. Backend
```bash
cd backend && docker compose up -d        # PostgreSQL 16 and dev identity provider
cd gym-service && ./gradlew quarkusDev    # starts on :8080, applies Flyway migrations
./gradlew test                            # unit, integration (Testcontainers) and contract tests
```
Expected: health endpoint is up, tests green, coverage gate (80% domain and application) passes.

## 2. Angular
```bash
cd frontend/angular-gym && npm ci && npm test && npm start   # proxy to :8080 via proxy.conf.json
```
Expected: sign in as a trainer, dashboard lists assigned clients, safety-flagged client appears first.

## 3. iOS and Android
```bash
xcodebuild test -scheme GymApp -destination 'platform=iOS Simulator,name=iPhone 15'   # in frontend/ios-gym/GymApp
cd frontend/android-gym && ./gradlew testDebugUnitTest assembleDebug
```
Expected: Today, Workout and Nutrition screens render with loading, empty, error and success states.

## 4. End-to-end scenarios (match spec independent tests)
1. Platform admin creates a gym; gym admin invites a trainer and creates a client; submit a screening with a "yes"; client is blocked; record clearance; block lifts.
2. Trainer builds and assigns a program; client logs 3 sets offline, reconnects, finishes; no duplicate sets; summary shows volume and e1RM.
3. Create a cut goal for the sample client; nutrition target is 2,238 kcal, 159 / 261 / 62 g.
4. Log 150 g cooked chicken at lunch: 248 kcal and 46.5 g protein; send the same entry twice: one row.
5. Calculators: Navy 18.5%, Epley 101.3 kg, Brzycki 99.3 kg, BMR 1,804 kcal.
6. Use a second gym's token on the first gym's ids: every call returns 404.
7. Notifications: record an injury as a client and confirm the coach gets an in-app notification and a push on the test device.
8. Export: request a data export, wait for "completed", download the archive through the signed link and confirm it expires after 15 minutes.
9. Performance: run the load test (`./gradlew gatlingRun`) and confirm p95 under 300 ms reads and 500 ms writes; confirm first screen under 2 s on a mid-range device.
