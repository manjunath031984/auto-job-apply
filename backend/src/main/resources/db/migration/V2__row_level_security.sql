-- Supabase RLS: users may only access their own rows.
-- Backend uses a privileged DB role (bypasses RLS). Policies protect direct client access.

ALTER TABLE users ENABLE ROW LEVEL SECURITY;
ALTER TABLE profiles ENABLE ROW LEVEL SECURITY;
ALTER TABLE resumes ENABLE ROW LEVEL SECURITY;
ALTER TABLE resume_versions ENABLE ROW LEVEL SECURITY;
ALTER TABLE resume_chunks ENABLE ROW LEVEL SECURITY;
ALTER TABLE jobs ENABLE ROW LEVEL SECURITY;
ALTER TABLE job_matches ENABLE ROW LEVEL SECURITY;
ALTER TABLE applications ENABLE ROW LEVEL SECURITY;
ALTER TABLE application_status_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE generated_resumes ENABLE ROW LEVEL SECURITY;
ALTER TABLE cover_letters ENABLE ROW LEVEL SECURITY;
ALTER TABLE application_answers ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;

ALTER TABLE users FORCE ROW LEVEL SECURITY;
ALTER TABLE profiles FORCE ROW LEVEL SECURITY;
ALTER TABLE resumes FORCE ROW LEVEL SECURITY;
ALTER TABLE resume_versions FORCE ROW LEVEL SECURITY;
ALTER TABLE resume_chunks FORCE ROW LEVEL SECURITY;
ALTER TABLE jobs FORCE ROW LEVEL SECURITY;
ALTER TABLE job_matches FORCE ROW LEVEL SECURITY;
ALTER TABLE applications FORCE ROW LEVEL SECURITY;
ALTER TABLE application_status_history FORCE ROW LEVEL SECURITY;
ALTER TABLE generated_resumes FORCE ROW LEVEL SECURITY;
ALTER TABLE cover_letters FORCE ROW LEVEL SECURITY;
ALTER TABLE application_answers FORCE ROW LEVEL SECURITY;
ALTER TABLE audit_logs FORCE ROW LEVEL SECURITY;

-- Helper: current auth user id from JWT claim (Supabase auth.uid())
CREATE OR REPLACE FUNCTION app_current_user_id()
RETURNS UUID AS $$
BEGIN
    RETURN NULLIF(current_setting('request.jwt.claim.sub', true), '')::uuid;
EXCEPTION
    WHEN others THEN
        RETURN NULL;
END;
$$ LANGUAGE plpgsql STABLE;

CREATE OR REPLACE FUNCTION app_is_admin()
RETURNS BOOLEAN AS $$
DECLARE
    role_claim TEXT;
BEGIN
    role_claim := COALESCE(
        NULLIF(current_setting('request.jwt.claim.role', true), ''),
        NULLIF(current_setting('request.jwt.claim.app_metadata', true)::jsonb ->> 'role', '')
    );
    IF role_claim = 'ADMIN' OR role_claim = 'service_role' THEN
        RETURN TRUE;
    END IF;
    RETURN EXISTS (
        SELECT 1 FROM users u
        WHERE u.id = app_current_user_id()
          AND u.role = 'ADMIN'
          AND u.status = 'ACTIVE'
    );
EXCEPTION
    WHEN others THEN
        RETURN FALSE;
END;
$$ LANGUAGE plpgsql STABLE SECURITY DEFINER SET search_path = public;

-- users
CREATE POLICY users_select_own ON users
    FOR SELECT USING (id = app_current_user_id() OR app_is_admin());
CREATE POLICY users_update_own ON users
    FOR UPDATE USING (id = app_current_user_id() OR app_is_admin())
    WITH CHECK (id = app_current_user_id() OR app_is_admin());

-- profiles
CREATE POLICY profiles_select_own ON profiles
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY profiles_insert_own ON profiles
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY profiles_update_own ON profiles
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY profiles_delete_own ON profiles
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- resumes
CREATE POLICY resumes_select_own ON resumes
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resumes_insert_own ON resumes
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resumes_update_own ON resumes
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resumes_delete_own ON resumes
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- resume_versions
CREATE POLICY resume_versions_select_own ON resume_versions
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resume_versions_insert_own ON resume_versions
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resume_versions_update_own ON resume_versions
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resume_versions_delete_own ON resume_versions
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- resume_chunks
CREATE POLICY resume_chunks_select_own ON resume_chunks
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resume_chunks_insert_own ON resume_chunks
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resume_chunks_update_own ON resume_chunks
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY resume_chunks_delete_own ON resume_chunks
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- jobs: readable when public listing OR owned by creator; writes only by creator/admin
CREATE POLICY jobs_select_visible ON jobs
    FOR SELECT USING (
        created_by_user_id IS NULL
        OR created_by_user_id = app_current_user_id()
        OR app_is_admin()
    );
CREATE POLICY jobs_insert_own ON jobs
    FOR INSERT WITH CHECK (created_by_user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY jobs_update_own ON jobs
    FOR UPDATE USING (created_by_user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (created_by_user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY jobs_delete_own ON jobs
    FOR DELETE USING (created_by_user_id = app_current_user_id() OR app_is_admin());

-- job_matches
CREATE POLICY job_matches_select_own ON job_matches
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY job_matches_insert_own ON job_matches
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY job_matches_update_own ON job_matches
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY job_matches_delete_own ON job_matches
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- applications
CREATE POLICY applications_select_own ON applications
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY applications_insert_own ON applications
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY applications_update_own ON applications
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY applications_delete_own ON applications
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- application_status_history
CREATE POLICY app_status_history_select_own ON application_status_history
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY app_status_history_insert_own ON application_status_history
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());

-- generated_resumes
CREATE POLICY generated_resumes_select_own ON generated_resumes
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY generated_resumes_insert_own ON generated_resumes
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY generated_resumes_update_own ON generated_resumes
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY generated_resumes_delete_own ON generated_resumes
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- cover_letters
CREATE POLICY cover_letters_select_own ON cover_letters
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY cover_letters_insert_own ON cover_letters
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY cover_letters_update_own ON cover_letters
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY cover_letters_delete_own ON cover_letters
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- application_answers
CREATE POLICY application_answers_select_own ON application_answers
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY application_answers_insert_own ON application_answers
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY application_answers_update_own ON application_answers
    FOR UPDATE USING (user_id = app_current_user_id() OR app_is_admin())
    WITH CHECK (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY application_answers_delete_own ON application_answers
    FOR DELETE USING (user_id = app_current_user_id() OR app_is_admin());

-- audit_logs: users can read own; inserts allowed for authenticated user matching user_id
CREATE POLICY audit_logs_select_own ON audit_logs
    FOR SELECT USING (user_id = app_current_user_id() OR app_is_admin());
CREATE POLICY audit_logs_insert_own ON audit_logs
    FOR INSERT WITH CHECK (user_id = app_current_user_id() OR app_is_admin() OR user_id IS NULL);
