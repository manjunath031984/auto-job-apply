package com.autojobapply.persistence;

import com.autojobapply.support.AbstractIntegrationTest;
import com.autojobapply.user.domain.Profile;
import com.autojobapply.user.domain.UserAccount;
import com.autojobapply.auth.model.Role;
import com.autojobapply.user.repository.ProfileRepository;
import com.autojobapply.user.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class FlywayAndRepositoryIT extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private ProfileRepository profileRepository;

    @Test
    void flywayMigrationsApplied() {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from flyway_schema_history where success = true",
                Integer.class
        );
        assertThat(count).isGreaterThanOrEqualTo(3);
    }

    @Test
    void requiredTablesExist() {
        List<String> tables = jdbcTemplate.queryForList(
                """
                        select table_name from information_schema.tables
                        where table_schema = 'public'
                          and table_name in (
                            'users','profiles','resumes','resume_versions','resume_chunks','jobs','job_matches',
                            'applications','application_status_history','generated_resumes','cover_letters',
                            'application_answers','audit_logs'
                          )
                        order by table_name
                        """,
                String.class
        );
        assertThat(tables).containsExactlyInAnyOrder(
                "users", "profiles", "resumes", "resume_versions", "resume_chunks", "jobs", "job_matches",
                "applications", "application_status_history", "generated_resumes", "cover_letters",
                "application_answers", "audit_logs"
        );
    }

    @Test
    void pgvectorExtensionIsAvailable() {
        Integer exists = jdbcTemplate.queryForObject(
                "select count(*) from pg_extension where extname = 'vector'",
                Integer.class
        );
        assertThat(exists).isEqualTo(1);
    }

    @Test
    void rlsIsEnabledOnOwnedTables() {
        List<Map<String, Object>> rows = jdbcTemplate.queryForList(
                """
                        select relname, relrowsecurity, relforcerowsecurity
                        from pg_class
                        where relname in ('profiles','resumes','applications','generated_resumes','cover_letters')
                        """
        );
        assertThat(rows).isNotEmpty();
        assertThat(rows).allSatisfy(row -> {
            assertThat(row.get("relrowsecurity")).isEqualTo(true);
            assertThat(row.get("relforcerowsecurity")).isEqualTo(true);
        });
    }

    @Test
    @Transactional
    void uniqueEmailConstraintIsEnforced() {
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();
        userAccountRepository.save(new UserAccount(id1, "dup@example.com", Role.USER));
        userAccountRepository.flush();

        assertThatThrownBy(() -> {
            userAccountRepository.save(new UserAccount(id2, "dup@example.com", Role.USER));
            userAccountRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    void profileUserIdUniqueConstraintIsEnforced() {
        UUID userId = UUID.randomUUID();
        userAccountRepository.save(new UserAccount(userId, "profile-owner@example.com", Role.USER));
        profileRepository.save(new Profile(userId));
        profileRepository.flush();

        assertThatThrownBy(() -> {
            profileRepository.save(new Profile(userId));
            profileRepository.flush();
        }).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void resumeChunkBlankContentIsRejected() {
        UUID userId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into users(id, email, role, status) values (?,?,?,?)",
                userId, "chunk@example.com", "USER", "ACTIVE"
        );
        UUID resumeId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into resumes(id, user_id, title, status, is_primary) values (?,?,?,?,?)",
                resumeId, userId, "R", "UPLOADED", false
        );
        UUID versionId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into resume_versions(id, resume_id, user_id, version_number, content_text) values (?,?,?,?,?)",
                versionId, resumeId, userId, 1, "text"
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                "insert into resume_chunks(id, resume_version_id, user_id, chunk_index, content) values (?,?,?,?,?)",
                UUID.randomUUID(), versionId, userId, 0, "   "
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void applicationSubmittedRequiresTimestamp() {
        UUID userId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into users(id, email, role, status) values (?,?,?,?)",
                userId, "app-constraint@example.com", "USER", "ACTIVE"
        );
        UUID jobId = UUID.randomUUID();
        jdbcTemplate.update(
                "insert into jobs(id, source, title, created_by_user_id) values (?,?,?,?)",
                jobId, "MANUAL", "Role", userId
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                "insert into applications(id, user_id, job_id, status, submitted_at) values (?,?,?,?,?)",
                UUID.randomUUID(), userId, jobId, "SUBMITTED", null
        )).isInstanceOf(DataIntegrityViolationException.class);
    }
}
