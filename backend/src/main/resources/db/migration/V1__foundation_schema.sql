-- Phase 1 foundation schema: extensions, core tables, indexes, triggers
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
CREATE EXTENSION IF NOT EXISTS "vector";

CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TABLE users (
    id              UUID PRIMARY KEY,
    email           VARCHAR(320) NOT NULL,
    role            VARCHAR(32)  NOT NULL DEFAULT 'USER',
    status          VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT users_email_unique UNIQUE (email),
    CONSTRAINT users_role_check CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT users_status_check CHECK (status IN ('ACTIVE', 'DISABLED', 'PENDING'))
);

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE profiles (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    full_name       VARCHAR(200),
    phone           VARCHAR(50),
    location        VARCHAR(200),
    headline        VARCHAR(300),
    summary         TEXT,
    linkedin_url    VARCHAR(500),
    github_url      VARCHAR(500),
    portfolio_url   VARCHAR(500),
    preferences     JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT profiles_user_id_unique UNIQUE (user_id)
);

CREATE TRIGGER trg_profiles_updated_at
    BEFORE UPDATE ON profiles
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_profiles_user_id ON profiles(user_id);

CREATE TABLE resumes (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title               VARCHAR(200) NOT NULL,
    storage_path        VARCHAR(1000),
    original_filename   VARCHAR(500),
    content_type        VARCHAR(200),
    file_size_bytes     BIGINT,
    status              VARCHAR(32)  NOT NULL DEFAULT 'UPLOADED',
    is_primary          BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT resumes_status_check CHECK (status IN ('UPLOADED', 'PARSED', 'FAILED', 'ARCHIVED')),
    CONSTRAINT resumes_file_size_check CHECK (file_size_bytes IS NULL OR file_size_bytes >= 0)
);

CREATE TRIGGER trg_resumes_updated_at
    BEFORE UPDATE ON resumes
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_resumes_user_id ON resumes(user_id);
CREATE INDEX idx_resumes_user_primary ON resumes(user_id, is_primary) WHERE is_primary = TRUE;

CREATE TABLE resume_versions (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resume_id       UUID         NOT NULL REFERENCES resumes(id) ON DELETE CASCADE,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    version_number  INTEGER      NOT NULL,
    content_text    TEXT,
    parsed_json     JSONB        NOT NULL DEFAULT '{}'::jsonb,
    storage_path    VARCHAR(1000),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT resume_versions_resume_version_unique UNIQUE (resume_id, version_number),
    CONSTRAINT resume_versions_version_positive CHECK (version_number > 0)
);

CREATE TRIGGER trg_resume_versions_updated_at
    BEFORE UPDATE ON resume_versions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_resume_versions_user_id ON resume_versions(user_id);
CREATE INDEX idx_resume_versions_resume_id ON resume_versions(resume_id);

CREATE TABLE resume_chunks (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    resume_version_id   UUID         NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    user_id             UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    chunk_index         INTEGER      NOT NULL,
    content             TEXT         NOT NULL,
    embedding           vector(1536),
    metadata            JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT resume_chunks_version_index_unique UNIQUE (resume_version_id, chunk_index),
    CONSTRAINT resume_chunks_index_non_negative CHECK (chunk_index >= 0),
    CONSTRAINT resume_chunks_content_not_blank CHECK (char_length(trim(content)) > 0)
);

CREATE TRIGGER trg_resume_chunks_updated_at
    BEFORE UPDATE ON resume_chunks
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_resume_chunks_user_id ON resume_chunks(user_id);
CREATE INDEX idx_resume_chunks_version_id ON resume_chunks(resume_version_id);

CREATE TABLE jobs (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    external_id         VARCHAR(200),
    source              VARCHAR(100) NOT NULL DEFAULT 'MANUAL',
    title               VARCHAR(500) NOT NULL,
    company             VARCHAR(300),
    location            VARCHAR(300),
    description         TEXT,
    url                 VARCHAR(1000),
    posted_at           TIMESTAMPTZ,
    raw_payload         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_by_user_id  UUID         REFERENCES users(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT jobs_source_not_blank CHECK (char_length(trim(source)) > 0),
    CONSTRAINT jobs_title_not_blank CHECK (char_length(trim(title)) > 0)
);

CREATE TRIGGER trg_jobs_updated_at
    BEFORE UPDATE ON jobs
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_jobs_created_by_user_id ON jobs(created_by_user_id);
CREATE INDEX idx_jobs_source_external ON jobs(source, external_id);
CREATE UNIQUE INDEX uq_jobs_source_external_id
    ON jobs(source, external_id)
    WHERE external_id IS NOT NULL;

CREATE TABLE job_matches (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID           NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    job_id          UUID           NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    resume_id       UUID           REFERENCES resumes(id) ON DELETE SET NULL,
    score           NUMERIC(5, 4),
    rationale       TEXT,
    status          VARCHAR(32)    NOT NULL DEFAULT 'NEW',
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT NOW(),
    CONSTRAINT job_matches_status_check CHECK (status IN ('NEW', 'VIEWED', 'DISMISSED', 'SHORTLISTED')),
    CONSTRAINT job_matches_score_range CHECK (score IS NULL OR (score >= 0 AND score <= 1)),
    CONSTRAINT job_matches_user_job_resume_unique UNIQUE (user_id, job_id, resume_id)
);

CREATE TRIGGER trg_job_matches_updated_at
    BEFORE UPDATE ON job_matches
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_job_matches_user_id ON job_matches(user_id);
CREATE INDEX idx_job_matches_job_id ON job_matches(job_id);

CREATE TABLE applications (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    job_id          UUID         NOT NULL REFERENCES jobs(id) ON DELETE CASCADE,
    resume_id       UUID         REFERENCES resumes(id) ON DELETE SET NULL,
    status          VARCHAR(32)  NOT NULL DEFAULT 'DRAFT',
    submitted_at    TIMESTAMPTZ,
    notes           TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT applications_status_check CHECK (
        status IN ('DRAFT', 'READY', 'SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN')
    ),
    CONSTRAINT applications_submitted_requires_timestamp CHECK (
        (status <> 'SUBMITTED') OR (submitted_at IS NOT NULL)
    )
);

CREATE TRIGGER trg_applications_updated_at
    BEFORE UPDATE ON applications
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_applications_user_id ON applications(user_id);
CREATE INDEX idx_applications_job_id ON applications(job_id);
CREATE INDEX idx_applications_status ON applications(status);

CREATE TABLE application_status_history (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id  UUID         NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    from_status     VARCHAR(32),
    to_status       VARCHAR(32)  NOT NULL,
    changed_by      UUID         REFERENCES users(id) ON DELETE SET NULL,
    note            TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT application_status_history_to_status_check CHECK (
        to_status IN ('DRAFT', 'READY', 'SUBMITTED', 'IN_REVIEW', 'INTERVIEW', 'OFFER', 'REJECTED', 'WITHDRAWN')
    )
);

CREATE INDEX idx_app_status_history_application_id ON application_status_history(application_id);
CREATE INDEX idx_app_status_history_user_id ON application_status_history(user_id);

CREATE TABLE generated_resumes (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    application_id  UUID         REFERENCES applications(id) ON DELETE SET NULL,
    resume_id       UUID         REFERENCES resumes(id) ON DELETE SET NULL,
    title           VARCHAR(200) NOT NULL DEFAULT 'Generated Resume',
    content         TEXT         NOT NULL,
    storage_path    VARCHAR(1000),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT generated_resumes_content_not_blank CHECK (char_length(trim(content)) > 0)
);

CREATE TRIGGER trg_generated_resumes_updated_at
    BEFORE UPDATE ON generated_resumes
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_generated_resumes_user_id ON generated_resumes(user_id);
CREATE INDEX idx_generated_resumes_application_id ON generated_resumes(application_id);

CREATE TABLE cover_letters (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    application_id  UUID         REFERENCES applications(id) ON DELETE SET NULL,
    title           VARCHAR(200) NOT NULL DEFAULT 'Cover Letter',
    content         TEXT         NOT NULL,
    storage_path    VARCHAR(1000),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT cover_letters_content_not_blank CHECK (char_length(trim(content)) > 0)
);

CREATE TRIGGER trg_cover_letters_updated_at
    BEFORE UPDATE ON cover_letters
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_cover_letters_user_id ON cover_letters(user_id);
CREATE INDEX idx_cover_letters_application_id ON cover_letters(application_id);

CREATE TABLE application_answers (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    application_id  UUID         NOT NULL REFERENCES applications(id) ON DELETE CASCADE,
    user_id         UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    question        TEXT         NOT NULL,
    answer          TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT application_answers_question_not_blank CHECK (char_length(trim(question)) > 0)
);

CREATE TRIGGER trg_application_answers_updated_at
    BEFORE UPDATE ON application_answers
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE INDEX idx_application_answers_user_id ON application_answers(user_id);
CREATE INDEX idx_application_answers_application_id ON application_answers(application_id);

CREATE TABLE audit_logs (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID,
    action          VARCHAR(100) NOT NULL,
    resource_type   VARCHAR(100),
    resource_id     UUID,
    ip_address      VARCHAR(64),
    correlation_id  VARCHAR(100),
    details         JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    CONSTRAINT audit_logs_action_not_blank CHECK (char_length(trim(action)) > 0)
);

CREATE INDEX idx_audit_logs_user_id ON audit_logs(user_id);
CREATE INDEX idx_audit_logs_resource ON audit_logs(resource_type, resource_id);
CREATE INDEX idx_audit_logs_created_at ON audit_logs(created_at);
