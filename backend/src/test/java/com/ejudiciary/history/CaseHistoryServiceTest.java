package com.ejudiciary.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.List;

import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.domain.CaseHistoryEntry;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** What CaseHistoryService writes. Atomicity with the caller's transaction is in CaseHistoryTransactionTest. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CaseHistoryServiceTest {

    private static final Clock FIXED = Clock.fixed(Instant.parse("2026-11-29T00:00:00Z"), ZoneId.of("Asia/Karachi"));

    @Autowired CaseHistoryEntryRepository entries;
    @Autowired CourtCaseRepository cases;
    @Autowired UserAccountRepository users;
    @Autowired CaseHistoryService springService;

    private CaseHistoryService service;
    private UserAccount clerk;
    private CourtCase courtCase;

    @BeforeEach
    void setUp() {
        service = new CaseHistoryService(entries, cases, users, FIXED);

        clerk = new UserAccount();
        clerk.setUsername("hist-clerk");
        clerk.setPasswordHash("x");
        clerk.setDisplayName("History Clerk");
        clerk.setRole(Role.CLERK);
        clerk.setActive(true);
        users.saveAndFlush(clerk);

        courtCase = new CourtCase();
        courtCase.setCaseNumber("HIST-0001");
        courtCase.setCaseType("CIVIL");
        courtCase.setTitle("A v. B");
        courtCase.setFilingDate(LocalDate.of(2026, 1, 5));
        courtCase.setCurrentStatus(CaseStatus.FILED);
        courtCase.setRegisteredBy(clerk);
        cases.saveAndFlush(courtCase);
    }

    @Test
    void recordsOneEntryWithAllFieldsAndTheClockTime() {
        service.record(courtCase.getId(), HistoryEventType.STATUS_UPDATE, "Moved to IN_PROGRESS",
                CaseStatus.IN_PROGRESS, clerk.getId());

        List<CaseHistoryEntry> history = entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId());
        assertThat(history).hasSize(1);
        CaseHistoryEntry entry = history.get(0);
        assertThat(entry.getEventType()).isEqualTo(HistoryEventType.STATUS_UPDATE);
        assertThat(entry.getDescription()).isEqualTo("Moved to IN_PROGRESS");
        assertThat(entry.getResultingStatus()).isEqualTo("IN_PROGRESS");
        assertThat(entry.getPerformedBy().getId()).isEqualTo(clerk.getId());
        assertThat(entry.getOccurredAt()).isEqualTo(LocalDateTime.of(2026, 11, 29, 5, 0));   // Karachi time from the Clock
    }

    @Test
    void resultingStatusAndPerformerAreOptional() {
        service.record(courtCase.getId(), HistoryEventType.HEARING_SCHEDULED, "Hearing HRG-2026-0001 scheduled", null, null);

        CaseHistoryEntry entry = entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId()).get(0);
        assertThat(entry.getResultingStatus()).isNull();
        assertThat(entry.getPerformedBy()).isNull();
    }

    @Test
    void entriesComeBackInTheOrderTheyWereRecorded() {
        service.record(courtCase.getId(), HistoryEventType.REGISTRATION, "Case registered", CaseStatus.FILED, clerk.getId());
        service.record(courtCase.getId(), HistoryEventType.JUDGE_ASSIGNED, "Judge assigned", null, clerk.getId());

        assertThat(entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId()))
                .extracting(CaseHistoryEntry::getEventType)
                .containsExactly(HistoryEventType.REGISTRATION, HistoryEventType.JUDGE_ASSIGNED);
    }

    @Test
    void descriptionIsTrimmed() {
        service.record(courtCase.getId(), HistoryEventType.REGISTRATION, "  Case registered  ", null, null);

        assertThat(entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId()).get(0).getDescription())
                .isEqualTo("Case registered");
    }

    @Test
    void aVeryLongDescriptionIsCutToTheColumnSizeInsteadOfFailing() {
        service.record(courtCase.getId(), HistoryEventType.STATUS_UPDATE, "x".repeat(900), null, null);

        String stored = entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId()).get(0).getDescription();
        assertThat(stored).hasSize(500).endsWith("…");
    }

    @Test
    void unknownCaseIsNotFound() {
        assertThatThrownBy(() -> service.record(987654L, HistoryEventType.REGISTRATION, "x", null, null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void unknownPerformerIsAProgrammingError() {
        assertThatThrownBy(() -> service.record(courtCase.getId(), HistoryEventType.REGISTRATION, "x", null, 987654L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void missingArgumentsAreRejected() {
        Long id = courtCase.getId();
        assertThatThrownBy(() -> service.record(null, HistoryEventType.REGISTRATION, "x", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(id, null, "x", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(id, HistoryEventType.REGISTRATION, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.record(id, HistoryEventType.REGISTRATION, "   ", null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(id)).isEmpty();
    }

    @Test
    void theServiceOffersNoWayToChangeOrRemoveHistory() {                       // append-only
        List<String> publicMethods = Arrays.stream(CaseHistoryService.class.getDeclaredMethods())
                .filter(m -> Modifier.isPublic(m.getModifiers()))
                .map(Method::getName)
                .toList();

        assertThat(publicMethods).containsExactly("record");
    }

    @Test
    void theSpringManagedBeanWorksInsideACallersTransaction() {
        springService.record(courtCase.getId(), HistoryEventType.REGISTRATION, "Case registered", CaseStatus.FILED, clerk.getId());

        assertThat(entries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId())).hasSize(1);
    }
}
