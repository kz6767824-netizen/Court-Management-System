package com.ejudiciary.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.CauseListEntryRepository;
import com.ejudiciary.domain.repository.CauseListRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

/**
 * Entities map the Flyway schema (checked by Hibernate validate when the context starts),
 * and the finder methods that later waves rely on behave as documented.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class DomainRepositoriesTest {

    private static final LocalDateTime TEN = LocalDateTime.of(2026, 12, 1, 10, 0);
    private static final LocalDateTime TEN_THIRTY = LocalDateTime.of(2026, 12, 1, 10, 30);
    private static final List<HearingStatus> ACTIVE = List.of(HearingStatus.PENDING, HearingStatus.SCHEDULED);

    @Autowired UserAccountRepository users;
    @Autowired CourtCaseRepository cases;
    @Autowired CasePartyRepository parties;
    @Autowired JudgeAssignmentRepository judgeAssignments;
    @Autowired HearingRepository hearings;
    @Autowired CaseHistoryEntryRepository history;
    @Autowired CauseListRepository causeLists;
    @Autowired CauseListEntryRepository causeListEntries;

    private UserAccount clerk;
    private UserAccount judge;
    private CourtCase courtCase;

    @BeforeEach
    void baseData() {
        clerk = user("clerk1", Role.CLERK);
        judge = user("judge1", Role.JUDGE);
        courtCase = newCase("CASE-2026-0001");
    }

    @Test
    void userCanBeFoundByUsernameAndRole() {
        assertThat(users.findByUsername("judge1")).isPresent();
        assertThat(users.existsByUsername("judge1")).isTrue();
        assertThat(users.existsByUsername("nobody")).isFalse();
        assertThat(users.findByRole(Role.JUDGE)).extracting(UserAccount::getUsername).containsExactly("judge1");
        assertThat(users.findByUsername("judge1").orElseThrow().isActive()).isTrue();
    }

    @Test
    void caseIsFoundByCaseNumber() {
        assertThat(cases.findByCaseNumber("CASE-2026-0001")).isPresent();
        assertThat(cases.existsByCaseNumber("CASE-2026-0002")).isFalse();
    }

    @Test
    void currentJudgeIsTheAssignmentWithoutAnEndDate() {
        UserAccount oldJudge = user("judge0", Role.JUDGE);
        assign(oldJudge, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 1));
        assign(judge, LocalDate.of(2026, 3, 1), null);

        assertThat(judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(courtCase.getId()))
                .get().extracting(a -> a.getJudge().getUsername()).isEqualTo("judge1");
        assertThat(judgeAssignments.findByCourtCaseIdOrderByAssignedOnAscIdAsc(courtCase.getId())).hasSize(2);
    }

    @Test
    void casePartyLookups() {
        UserAccount plaintiff = user("lit1", Role.LITIGANT);
        UserAccount defendant = user("lit2", Role.LITIGANT);
        party(plaintiff, PartyRole.PLAINTIFF);
        party(defendant, PartyRole.DEFENDANT);

        assertThat(parties.findByCourtCaseId(courtCase.getId())).hasSize(2);
        assertThat(parties.existsByCourtCaseIdAndLitigantId(courtCase.getId(), plaintiff.getId())).isTrue();
        assertThat(parties.existsByCourtCaseIdAndLitigantId(courtCase.getId(), judge.getId())).isFalse();
    }

    @Test
    void doubleBookingIsDetectedByServiceQueryAndByTheDatabase() {            // UC-06 / UC-07
        hearing("HRG-2026-0001", TEN, HearingStatus.PENDING);

        assertThat(hearings.existsByJudgeIdAndScheduledAtAndStatusIn(judge.getId(), TEN, ACTIVE)).isTrue();
        assertThat(hearings.existsByJudgeIdAndScheduledAtAndStatusIn(judge.getId(), TEN_THIRTY, ACTIVE)).isFalse();
        assertThat(hearings.existsByJudgeIdAndScheduledAtAndStatusIn(judge.getId(), TEN, List.of(HearingStatus.COMPLETED))).isFalse();

        assertThatThrownBy(() -> hearing("HRG-2026-0002", TEN, HearingStatus.SCHEDULED))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void hearingsOfADayComeBackInTimeOrderWithoutPendingOnes() {              // UC-08 cause list source
        hearing("HRG-2026-0003", TEN_THIRTY, HearingStatus.SCHEDULED);
        hearing("HRG-2026-0004", TEN, HearingStatus.SCHEDULED);
        UserAccount other = user("judge2", Role.JUDGE);
        hearings.saveAndFlush(newHearing("HRG-2026-0005", other, TEN, HearingStatus.PENDING));

        List<Hearing> day = hearings.findByScheduledAtBetweenAndStatusOrderByScheduledAtAsc(
                LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2026, 12, 1, 23, 59), HearingStatus.SCHEDULED);

        assertThat(day).extracting(Hearing::getHearingNumber).containsExactly("HRG-2026-0004", "HRG-2026-0003");
        assertThat(hearings.findByJudgeIdAndStatusOrderByScheduledAtAsc(other.getId(), HearingStatus.PENDING)).hasSize(1);
    }

    @Test
    void historyIsReadBackOldestFirst() {
        history.save(new CaseHistoryEntry(courtCase, TEN_THIRTY, HistoryEventType.STATUS_UPDATE, "Moved to IN_PROGRESS", "IN_PROGRESS", clerk));
        history.save(new CaseHistoryEntry(courtCase, TEN, HistoryEventType.REGISTRATION, "Case filed", "FILED", clerk));

        assertThat(history.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId()))
                .extracting(CaseHistoryEntry::getEventType)
                .containsExactly(HistoryEventType.REGISTRATION, HistoryEventType.STATUS_UPDATE);
    }

    @Test
    void historyRepositoryOffersNoUpdateOrDeleteApi() {                       // append-only rule
        List<String> names = Arrays.stream(CaseHistoryEntryRepository.class.getMethods()).map(Method::getName).toList();
        assertThat(names).noneMatch(n -> n.startsWith("delete") || n.startsWith("remove"));
        assertThat(names).contains("save", "findByCourtCaseIdOrderByOccurredAtAscIdAsc");
    }

    @Test
    void causeListEntriesAndPublishedListLookup() {                           // UC-08
        Hearing h1 = hearing("HRG-2026-0006", TEN, HearingStatus.SCHEDULED);
        Hearing h2 = hearing("HRG-2026-0007", TEN_THIRTY, HearingStatus.SCHEDULED);
        CauseList list = new CauseList();
        list.setListNumber("CL-2026-0001");
        list.setHearingDate(LocalDate.of(2026, 12, 1));
        list.setGeneratedAt(TEN);
        list.setPublished(false);
        causeLists.saveAndFlush(list);
        causeListEntries.saveAndFlush(entry(list, h2, 2));
        causeListEntries.saveAndFlush(entry(list, h1, 1));

        assertThat(causeListEntries.findByCauseListIdOrderBySequenceNumberAsc(list.getId()))
                .extracting(e -> e.getHearing().getHearingNumber())
                .containsExactly("HRG-2026-0006", "HRG-2026-0007");
        assertThat(causeLists.findFirstByHearingDateAndPublishedTrueOrderByGeneratedAtDescIdDesc(LocalDate.of(2026, 12, 1))).isEmpty();

        list.setPublished(true);
        causeLists.saveAndFlush(list);
        assertThat(causeLists.findFirstByHearingDateAndPublishedTrueOrderByGeneratedAtDescIdDesc(LocalDate.of(2026, 12, 1))).isPresent();
    }

    // ---- helpers ---------------------------------------------------------------------------

    private UserAccount user(String username, Role role) {
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash("not-a-real-hash");
        u.setDisplayName("Test " + username);
        u.setRole(role);
        u.setActive(true);
        return users.saveAndFlush(u);
    }

    private CourtCase newCase(String number) {
        CourtCase c = new CourtCase();
        c.setCaseNumber(number);
        c.setCaseType("CIVIL");
        c.setTitle("A v. B");
        c.setFilingDate(LocalDate.of(2026, 1, 5));
        c.setCurrentStatus(CaseStatus.FILED);
        c.setRegisteredBy(clerk);
        return cases.saveAndFlush(c);
    }

    private void assign(UserAccount j, LocalDate from, LocalDate to) {
        JudgeAssignment a = new JudgeAssignment();
        a.setCourtCase(courtCase);
        a.setJudge(j);
        a.setAssignedOn(from);
        a.setEndedOn(to);
        judgeAssignments.saveAndFlush(a);
    }

    private void party(UserAccount litigant, PartyRole role) {
        CaseParty p = new CaseParty();
        p.setCourtCase(courtCase);
        p.setLitigant(litigant);
        p.setPartyRole(role);
        p.setJoinedOn(LocalDate.of(2026, 1, 5));
        parties.saveAndFlush(p);
    }

    private Hearing newHearing(String number, UserAccount j, LocalDateTime at, HearingStatus status) {
        Hearing h = new Hearing();
        h.setHearingNumber(number);
        h.setCourtCase(courtCase);
        h.setJudge(j);
        h.setScheduledAt(at);
        h.setStatus(status);
        return h;
    }

    private Hearing hearing(String number, LocalDateTime at, HearingStatus status) {
        return hearings.saveAndFlush(newHearing(number, judge, at, status));
    }

    private CauseListEntry entry(CauseList list, Hearing h, int sequence) {
        CauseListEntry e = new CauseListEntry();
        e.setCauseList(list);
        e.setHearing(h);
        e.setSequenceNumber(sequence);
        return e;
    }
}
