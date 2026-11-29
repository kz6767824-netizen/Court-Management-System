package com.ejudiciary.history;

import java.time.Clock;
import java.time.LocalDateTime;

import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.domain.CaseHistoryEntry;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The only way to write the audit trail (ARCHITECTURE.md section 5): every status change, hearing event,
 * assignment and outcome calls record(...). It is append-only, so there is deliberately no update or delete.
 *
 * Transaction rule: record(...) joins the caller's transaction (REQUIRED). If the caller rolls back,
 * the history entry rolls back with it, so the log never describes something that did not happen.
 * Call it inside the same @Transactional service method that makes the change.
 */
@Service
public class CaseHistoryService {

    /** case_history_entry.description is VARCHAR(500). */
    static final int MAX_DESCRIPTION = 500;

    private final CaseHistoryEntryRepository entries;
    private final CourtCaseRepository cases;
    private final UserAccountRepository users;
    private final Clock clock;

    public CaseHistoryService(CaseHistoryEntryRepository entries, CourtCaseRepository cases,
            UserAccountRepository users, Clock clock) {
        this.entries = entries;
        this.cases = cases;
        this.users = users;
        this.clock = clock;
    }

    /**
     * Appends one entry to the history of a case; occurred_at is taken from the application Clock.
     *
     * @param resultingStatus the case status after the event, or null when the event does not change it
     *                        (e.g. HEARING_SCHEDULED)
     * @param performedByUserId who did it, or null for a system action
     * @throws NotFoundException        if the case does not exist
     * @throws IllegalArgumentException if type or description is missing, or the user id is unknown
     *                                  (a programming error in the caller, not a client error)
     */
    @Transactional(propagation = Propagation.REQUIRED)
    public void record(Long caseId, HistoryEventType type, String description, CaseStatus resultingStatus,
            Long performedByUserId) {
        if (caseId == null || type == null || description == null || description.isBlank()) {
            throw new IllegalArgumentException("caseId, type and a non-blank description are required");
        }
        CourtCase courtCase = cases.findById(caseId)
                .orElseThrow(() -> new NotFoundException("Case " + caseId + " not found"));
        UserAccount performedBy = null;
        if (performedByUserId != null) {
            performedBy = users.findById(performedByUserId)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown user " + performedByUserId));
        }

        entries.save(new CaseHistoryEntry(
                courtCase,
                LocalDateTime.now(clock),
                type,
                fit(description.trim()),
                resultingStatus == null ? null : resultingStatus.name(),
                performedBy));
    }

    /** Keeps a long free-text reason from failing the whole operation: cut to the column size with an ellipsis. */
    private static String fit(String description) {
        if (description.length() <= MAX_DESCRIPTION) {
            return description;
        }
        return description.substring(0, MAX_DESCRIPTION - 1) + "…";
    }
}
