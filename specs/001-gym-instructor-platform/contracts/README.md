# Contracts

The API contract is **`docs/swagger/openapi.yaml`** (OpenAPI 3.0.3, 70+ paths, all gym-scoped under `/gyms/{gym_id}` except `/me`, `/gyms`, `/muscles`, `/equipment` and `/calculators/*`). It is the single source of truth (constitution VI); it is not copied here.

## Rules for this feature
- Any endpoint change updates `docs/swagger/openapi.yaml` first.
- Add the shared `ServerError` (500, problem+json with trace id) response and reference it from every operation.
- Backend: a contract test checks each implemented route and status code against the file.
- Clients: DTOs and API clients are generated from the file (Angular, Swift, Kotlin).
- Offline-created records use `PUT` with a client UUID (sessions, sets, food log entries): first call 201, replay 200.
- `POST` creates accept an optional `Idempotency-Key`; 429 includes `Retry-After`.

## Story to path map
See the "Endpoints" line of each story in `FEATURE.md`.
- New endpoints to add to `docs/swagger/openapi.yaml` first: `GET /gyms/{gym_id}/notifications`, `POST .../notifications/{id}/read`, `PUT /device-tokens/{token_id}`, and `GET /gyms/{gym_id}/data-requests/{request_id}/export` (signed download link).
