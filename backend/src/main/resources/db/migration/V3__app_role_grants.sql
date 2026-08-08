-- Application DB role used by Spring Boot (bypasses RLS as table owner / BYPASSRLS if granted).
-- Secrets come from environment; this migration only prepares privileges for a named role.

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'auto_job_apply_app') THEN
        CREATE ROLE auto_job_apply_app LOGIN;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO auto_job_apply_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public TO auto_job_apply_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public TO auto_job_apply_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO auto_job_apply_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA public
    GRANT USAGE, SELECT ON SEQUENCES TO auto_job_apply_app;

-- Backend service role bypasses RLS intentionally; client JWTs still enforced in app layer + RLS.
ALTER ROLE auto_job_apply_app BYPASSRLS;
