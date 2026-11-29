package com.ejudiciary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies the Flyway schema (V1 + V2) against ARCHITECTURE.md section 3:
 * every table exists and the constraints the business rules depend on are enforced by the DB.
 * Each test rolls back, so the shared in-memory database stays clean.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchemaMigrationTest {

    private static final List<String> EXPECTED_TABLES = List.of(
            "user_account", "admin_profile", "clerk_profile", "judge_profile",
            "lawyer_profile", "litigant_profile", "court_case", "case_party",
            "judge_assignment", "legal_representation", "hearing", "hearing_outcome",
            "case_history_entry", "cause_list", "cause_list_entry", "number_sequence");

    private static final long CLERK = 9001;
    private static final long JUDGE = 9002;
    private static final long OTHER_JUDGE = 9003;
    private static final long LITIGANT = 9004;
    private static final long CASE = 9101;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void baseRows() {
        insertUser(CLERK, "clerk1", "CLERK");
        insertUser(JUDGE, "judge1", "JUDGE");
        insertUser(OTHER_JUDGE, "judge2", "JUDGE");
        insertUser(LITIGANT, "lit1", "LITIGANT");
        insertCase(CASE, "CASE-2026-0001");
    }

    @Test
    void allContractTablesExist() {
        List<String> tables = jdbc.queryForList(
                "SELECT LOWER(table_name) FROM information_schema.tables WHERE LOWER(table_schema) = 'public'",
                String.class);
        assertThat(tables).containsAll(EXPECTED_TABLES);
    }

    @Test
    void judgeCannotHaveTwoHearingsAtTheSameTime() {          // UC-06 / UC-07 double-booking guard
        insertHearing(9201, "HRG-2026-0001", JUDGE, "2026-12-01 10:00:00");
        assertThatThrownBy(() -> insertHearing(9202, "HRG-2026-0002", JUDGE, "2026-12-01 10:00:00"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void differentJudgesMayShareTheSameSlot() {
        insertHearing(9201, "HRG-2026-0001", JUDGE, "2026-12-01 10:00:00");
        assertThatCode(() -> insertHearing(9202, "HRG-2026-0002", OTHER_JUDGE, "2026-12-01 10:00:00"))
                .doesNotThrowAnyException();
    }

    @Test
    void adjournedHearingsWithoutADateNeverConflict() {       // scheduled_at NULL is allowed many times
        insertHearing(9201, "HRG-2026-0001", JUDGE, null);
        assertThatCode(() -> insertHearing(9202, "HRG-2026-0002", JUDGE, null))
                .doesNotThrowAnyException();
    }

    @Test
    void duplicateCaseNumberIsRejected() {                    // UC-02 extension 9a
        assertThatThrownBy(() -> insertCase(9102, "CASE-2026-0001"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void duplicateUsernameIsRejected() {                      // UC-12 extension 6a
        assertThatThrownBy(() -> insertUser(9005, "clerk1", "CLERK"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameLitigantCannotJoinACaseTwice() {
        insertParty(9301);
        assertThatThrownBy(() -> insertParty(9302))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyOneOutcomePerHearing() {                         // UC-09
        insertHearing(9201, "HRG-2026-0001", JUDGE, "2026-12-01 10:00:00");
        insertOutcome(9401, 9201);
        assertThatThrownBy(() -> insertOutcome(9402, 9201))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void hearingMustReferenceAnExistingCase() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO hearing (id, hearing_number, case_id, judge_id, status) VALUES (9203, 'HRG-2026-0003', 424242, ?, 'PENDING')",
                JUDGE))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void numberSequenceIsKeyedByPrefixAndYear() {
        jdbc.update("INSERT INTO number_sequence (seq_prefix, seq_year, last_number) VALUES ('SCHEMATEST', 2026, 1)");
        jdbc.update("INSERT INTO number_sequence (seq_prefix, seq_year, last_number) VALUES ('SCHEMATEST', 2027, 1)");
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO number_sequence (seq_prefix, seq_year, last_number) VALUES ('SCHEMATEST', 2026, 2)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    // ---- helpers -------------------------------------------------------------------------

    private void insertUser(long id, String username, String role) {
        jdbc.update("INSERT INTO user_account (id, username, password_hash, display_name, role) VALUES (?, ?, 'x', 'Test User', ?)",
                id, username, role);
    }

    private void insertCase(long id, String caseNumber) {
        jdbc.update("INSERT INTO court_case (id, case_number, case_type, title, filing_date, current_status, registered_by) "
                + "VALUES (?, ?, 'CIVIL', 'Test case', DATE '2026-01-05', 'FILED', ?)", id, caseNumber, CLERK);
    }

    private void insertHearing(long id, String number, long judgeId, String scheduledAt) {
        Timestamp ts = scheduledAt == null ? null : Timestamp.valueOf(scheduledAt);
        jdbc.update("INSERT INTO hearing (id, hearing_number, case_id, judge_id, scheduled_at, status) VALUES (?, ?, ?, ?, ?, 'PENDING')",
                id, number, CASE, judgeId, ts);
    }

    private void insertParty(long id) {
        jdbc.update("INSERT INTO case_party (id, case_id, litigant_id, party_role, joined_on) VALUES (?, ?, ?, 'PLAINTIFF', DATE '2026-01-05')",
                id, CASE, LITIGANT);
    }

    private void insertOutcome(long id, long hearingId) {
        jdbc.update("INSERT INTO hearing_outcome (id, hearing_id, recorded_at, outcome_type) VALUES (?, ?, TIMESTAMP '2026-12-01 11:00:00', 'NEXT_DATE_GIVEN')",
                id, hearingId);
    }
}
