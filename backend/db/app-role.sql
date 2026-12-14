-- Run once as the database owner, before the first start in a shared environment.
-- The service MUST connect as this role: it cannot bypass row-level security, so each gym
-- only sees its own rows. Migrations run as the owner (Flyway), the service never does.
-- Replace the password with a value from your secret store; never commit a real one.
CREATE ROLE gym_app LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD :'app_password';
GRANT USAGE ON SCHEMA public TO gym_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO gym_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO gym_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO gym_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT USAGE, SELECT ON SEQUENCES TO gym_app;
-- audit_log is append-only (trigger); the role still needs INSERT and SELECT only.
REVOKE UPDATE, DELETE ON audit_log FROM gym_app;
