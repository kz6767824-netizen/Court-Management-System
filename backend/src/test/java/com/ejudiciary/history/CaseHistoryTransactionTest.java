package com.ejudiciary.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.UUID;

import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Proves the key rule: history is written in the SAME transaction as the change it describes.
 * This class is deliberately NOT @Transactional, so each test controls real commits and rollbacks.
 * It cleans up its own committed rows (history has no delete API, so it uses JdbcTemplate).
 */
@SpringBootTest
@ActiveProfiles("test")
class CaseHistoryTransactionTest {

    @Autowired CaseHistoryService history;
    @Autowired UserAccountRepository users;
    @Autowired CourtCaseRepository cases;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired JdbcTemplate jdbc;

    private TransactionTemplate tx;
    private Long userId;
    private Long caseId;

    @BeforeEach
    void committedBaseData() {
        tx = new TransactionTemplate(transactionManager);
        String unique = UUID.randomUUID().toString().substring(0, 8);
        tx.executeWithoutResult(status -> {
            UserAccount clerk = new UserAccount();
            clerk.setUsername("txn-" + unique);
            clerk.setPasswordHash("x");
            clerk.setDisplayName("Txn Clerk");
            clerk.setRole(Role.CLERK);
            clerk.setActive(true);
            users.save(clerk);

            CourtCase courtCase = new CourtCase();
            courtCase.setCaseNumber("TXN-" + unique);
            courtCase.setCaseType("CIVIL");
            courtCase.setTitle("A v. B");
            courtCase.setFilingDate(LocalDate.of(2026, 1, 5));
            courtCase.setCurrentStatus(CaseStatus.FILED);
            courtCase.setRegisteredBy(clerk);
            cases.save(courtCase);

            userId = clerk.getId();
            caseId = courtCase.getId();
        });
    }

    @AfterEach
    void cleanUp() {
        jdbc.update("DELETE FROM case_history_entry WHERE case_id = ?", caseId);
        jdbc.update("DELETE FROM court_case WHERE id = ?", caseId);
        jdbc.update("DELETE FROM user_account WHERE id = ?", userId);
    }

    @Test
    void historyIsCommittedTogetherWithTheCallersTransaction() {
        tx.executeWithoutResult(status ->
                history.record(caseId, HistoryEventType.REGISTRATION, "Case registered", CaseStatus.FILED, userId));

        assertThat(historyCount()).isEqualTo(1);
    }

    @Test
    void historyIsRolledBackWhenTheCallerRollsBack() {
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            history.record(caseId, HistoryEventType.REGISTRATION, "Case registered", CaseStatus.FILED, userId);
            throw new IllegalStateException("simulated failure after the history was recorded");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(historyCount()).isZero();
    }

    @Test
    void theChangeAndItsHistoryRollBackTogether() {
        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            CourtCase courtCase = cases.findById(caseId).orElseThrow();
            courtCase.setCurrentStatus(CaseStatus.IN_PROGRESS);
            cases.saveAndFlush(courtCase);
            history.record(caseId, HistoryEventType.STATUS_UPDATE, "Moved to IN_PROGRESS", CaseStatus.IN_PROGRESS, userId);
            throw new IllegalStateException("simulated failure");
        })).isInstanceOf(IllegalStateException.class);

        String status = jdbc.queryForObject("SELECT current_status FROM court_case WHERE id = ?", String.class, caseId);
        assertThat(status).isEqualTo("FILED");
        assertThat(historyCount()).isZero();
    }

    private int historyCount() {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM case_history_entry WHERE case_id = ?", Integer.class, caseId);
        return count == null ? 0 : count;
    }
}
