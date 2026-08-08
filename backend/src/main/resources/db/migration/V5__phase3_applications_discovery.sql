-- Phase 3: application lifecycle, idempotency, discovery runs

-- Migrate legacy statuses to Phase 3 vocabulary
UPDATE applications SET status = 'SAVED' WHERE status = 'DRAFT';
UPDATE applications SET status = 'READY_TO_APPLY' WHERE status = 'READY';
UPDATE applications SET status = 'USER_REVIEW' WHERE status = 'IN_REVIEW';
UPDATE application_status_history SET from_status = 'SAVED' WHERE from_status = 'DRAFT';
UPDATE application_status_history SET from_status = 'READY_TO_APPLY' WHERE from_status = 'READY';
UPDATE application_status_history SET from_status = 'USER_REVIEW' WHERE from_status = 'IN_REVIEW';
UPDATE application_status_history SET to_status = 'SAVED' WHERE to_status = 'DRAFT';
UPDATE application_status_history SET to_status = 'READY_TO_APPLY' WHERE to_status = 'READY';
UPDATE application_status_history SET to_status = 'USER_REVIEW' WHERE to_status = 'IN_REVIEW';

ALTER TABLE applications DROP CONSTRAINT IF EXISTS applications_status_check;
ALTER TABLE applications
    ADD COLUMN IF NOT EXISTS resume_version_id UUID REFERENCES resume_versions(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS cover_letter_id UUID REFERENCES cover_letters(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS generated_resume_id UUID REFERENCES generated_resumes(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(120),
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE applications
    ADD CONSTRAINT applications_status_check CHECK (
        status IN (
            'SAVED', 'READY_TO_APPLY', 'USER_REVIEW', 'SUBMITTED',
            'REJECTED', 'INTERVIEW', 'OFFER', 'WITHDRAWN'
        )
    );

CREATE UNIQUE INDEX IF NOT EXISTS uq_applications_user_job_active
    ON applications(user_id, job_id)
    WHERE status NOT IN ('WITHDRAWN', 'REJECTED');

CREATE UNIQUE INDEX IF NOT EXISTS uq_applications_user_idempotency
    ON applications(user_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS application_status_history_to_status_check;
ALTER TABLE application_status_history
    ADD CONSTRAINT application_status_history_to_status_check CHECK (
        to_status IN (
            'SAVED', 'READY_TO_APPLY', 'USER_REVIEW', 'SUBMITTED',
            'REJECTED', 'INTERVIEW', 'OFFER', 'WITHDRAWN'
        )
    );

CREATE TABLE IF NOT EXISTS job_discovery_runs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    resume_id       UUID         REFERENCES resumes(id) ON DELETE SET NULL,
    status          VARCHAR(32)  NOT NULL DEFAULT 'DISCOVER',
    source          VARCHAR(100) NOT NULL DEFAULT 'PERMITTED_FEED',
    query           VARCHAR(500),
    discovered_count INTEGER     NOT NULL DEFAULT 0,
    matched_count   INTEGER      NOT NULL DEFAULT 0,
    result_payload  JSONB        NOT NULL DEFAULT '{}'::jsonb,
    error_message   TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT job_discovery_runs_status_check CHECK (
        status IN ('DISCOVER', 'NORMALIZE', 'DEDUPLICATE', 'ANALYZE', 'MATCH', 'RANK', 'USER_REVIEW', 'FAILED', 'COMPLETED')
    )
);

CREATE TRIGGER trg_job_discovery_runs_updated_at
    BEFORE UPDATE ON job_discovery_runs
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX IF NOT EXISTS idx_job_discovery_runs_user_id ON job_discovery_runs(user_id);

ALTER TABLE job_discovery_runs ENABLE ROW LEVEL SECURITY;
ALTER TABLE job_discovery_runs FORCE ROW LEVEL SECURITY;
CREATE POLICY job_discovery_runs_select_own ON job_discovery_runs
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY job_discovery_runs_insert_own ON job_discovery_runs
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY job_discovery_runs_update_own ON job_discovery_runs
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY job_discovery_runs_delete_own ON job_discovery_runs
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());
