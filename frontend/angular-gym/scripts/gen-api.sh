#!/usr/bin/env bash
# Regenerates the TypeScript types from the API contract (the single source of truth).
set -euo pipefail
cd "$(dirname "$0")/.."
npx openapi-typescript ../../docs/swagger/openapi.yaml -o src/app/core/api/generated/gym-api.d.ts
