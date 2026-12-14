# Bank Angular

Banking web application (Angular 19, standalone components). Talks only to the api-gateway.

- Design: `config/ux-ui/`
- Deployment, CI and OpenStack: `deployment/` (see `deployment/platform/README.md` at the repo root)
- Builds and tests run only in containers or CI: `deployment/docker/Dockerfile.test`, `.github/workflows/angular-bank.yml`
