# Build context: frontend/angular-bank/  (docker build -f deployment/docker/Dockerfile .)
# Built only in containers/CI (constitution Principle VIII).
FROM node:22.23.5-bookworm-slim AS builder
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginxinc/nginx-unprivileged:1.27.2-alpine
# nginx renders templates with envsubst at start; API_GATEWAY_URL is set per environment.
ENV API_GATEWAY_URL=http://api-gateway:89
# Patch OS packages of the base image (spec 006, D3), then drop back to the unprivileged user.
USER root
RUN apk upgrade --no-cache
COPY deployment/docker/default.conf.template /etc/nginx/templates/default.conf.template
COPY --from=builder /app/dist/angular-gym/browser/ /usr/share/nginx/html/
USER 101
EXPOSE 8080
