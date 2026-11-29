package com.ejudiciary.assignment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.domain.CaseHistoryEntry;
import com.ejudiciary.domain.CaseParty;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.LegalRepresentation;
import com.ejudiciary.domain.PartyRole;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.LegalRepresentationRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;

import jakarta.persistence.EntityManager;

/** UC-04 Assign Judge and Lawyer, through the real HTTP layer, security and H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AssignmentApiTest {

    private static final ZoneId KARACHI = ZoneId.of("Asia/Karachi");
    private static final LocalDate TODAY = LocalDate.now(KARACHI);
    private static final AtomicInteger SEQ = new AtomicInteger();

    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    @Autowired JwtService jwt;
    @Autowired UserAccountRepository users;
    @Autowired CourtCaseRepository courtCases;
    @Autowired CasePartyRepository parties;
    @Autowired JudgeAssignmentRepository judgeAssignments;
    @Autowired LegalRepresentationRepository representations;
    @Autowired HearingRepository hearings;
    @Autowired CaseHistoryEntryRepository historyEntries;

    private UserAccount admin;
    private UserAccount clerk;
    private UserAccount judgeA;
    private UserAccount judgeB;
    private UserAccount lawyerA;
    private UserAccount lawyerB;
    private UserAccount ali;
    private UserAccount khan;
    private CourtCase courtCase;
    private CaseParty aliParty;
    private CaseParty khanParty;

    @BeforeEach
    void setUp() {
        admin = user("asg_admin", Role.ADMIN);
        clerk = user("asg_clerk", Role.CLERK);
        judgeA = user("asg_judge_a", Role.JUDGE);
        judgeB = user("asg_judge_b", Role.JUDGE);
        lawyerA = user("asg_lawyer_a", Role.LAWYER);
        lawyerB = user("asg_lawyer_b", Role.LAWYER);
        ali = user("asg_ali", Role.LITIGANT);
        khan = user("asg_khan", Role.LITIGANT);
        courtCase = newCase();
        aliParty = newParty(courtCase, ali, PartyRole.PLAINTIFF);
        khanParty = newParty(courtCase, khan, PartyRole.DEFENDANT);
    }

    // ------------------------------------------------------------------ judge: main scenario

    @Test
    void firstJudgeAssignment_createsCurrentAssignmentAndHistory() throws Exception { // UC-04 main
        assignJudge(admin, courtCase.getId(), judgeA.getId()).andExpect(status().isNoContent());

        JudgeAssignment current = judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(courtCase.getId()).orElseThrow();
        assertThat(current.getJudge().getId()).isEqualTo(judgeA.getId());
        assertThat(current.getAssignedOn()).isEqualTo(TODAY);

        List<CaseHistoryEntry> entries = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getEventType()).isEqualTo(HistoryEventType.JUDGE_ASSIGNED);
        assertThat(entries.get(0).getDescription()).contains("asg_judge_a");
    }

    @Test
    void assignedJudgeNowSeesTheCase() throws Exception { // UC-04 + section 6 scoping
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(judgeA)))
                .andExpect(jsonPath("$.length()").value(0));
        assignJudge(admin, courtCase.getId(), judgeA.getId()).andExpect(status().isNoContent());
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(judgeA)))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(courtCase.getId()));
    }

    // ------------------------------------------------------------------ judge: reassignment rules

    @Test
    void reassign_endsPreviousAndMovesOnlyOpenFutureHearings() throws Exception { // UC-04 rule
        assignJudge(admin, courtCase.getId(), judgeA.getId()).andExpect(status().isNoContent());
        LocalDateTime now = LocalDateTime.now(KARACHI).truncatedTo(ChronoUnit.MINUTES);

        Hearing futureScheduled = hearing(judgeA, now.plusDays(3), HearingStatus.SCHEDULED);
        Hearing futurePending = hearing(judgeA, now.plusDays(4), HearingStatus.PENDING);
        Hearing adjournedNoDate = hearing(judgeA, null, HearingStatus.ADJOURNED);
        Hearing pastScheduled = hearing(judgeA, now.minusDays(3), HearingStatus.SCHEDULED);
        Hearing pastCompleted = hearing(judgeA, now.minusDays(5), HearingStatus.COMPLETED);
        Hearing futureCompleted = hearing(judgeA, now.plusDays(6), HearingStatus.COMPLETED);

        assignJudge(admin, courtCase.getId(), judgeB.getId()).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        List<JudgeAssignment> all = judgeAssignments.findByCourtCaseIdOrderByAssignedOnAscIdAsc(courtCase.getId());
        assertThat(all).hasSize(2);
        assertThat(all.get(0).getJudge().getId()).isEqualTo(judgeA.getId());
        assertThat(all.get(0).getEndedOn()).isEqualTo(TODAY);
        assertThat(all.get(1).getJudge().getId()).isEqualTo(judgeB.getId());
        assertThat(all.get(1).getEndedOn()).isNull();

        assertThat(judgeOf(futureScheduled)).isEqualTo(judgeB.getId());
        assertThat(judgeOf(futurePending)).isEqualTo(judgeB.getId());
        assertThat(judgeOf(adjournedNoDate)).isEqualTo(judgeB.getId());
        assertThat(judgeOf(pastScheduled)).isEqualTo(judgeA.getId());
        assertThat(judgeOf(pastCompleted)).isEqualTo(judgeA.getId());
        assertThat(judgeOf(futureCompleted)).isEqualTo(judgeA.getId());

        List<CaseHistoryEntry> entries = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId());
        assertThat(entries).hasSize(2);
        assertThat(entries.get(1).getEventType()).isEqualTo(HistoryEventType.JUDGE_ASSIGNED);
        assertThat(entries.get(1).getDescription()).contains("asg_judge_a", "asg_judge_b", "3 open hearing(s)");
    }

    @Test
    void reassign_failsWith409AndChangesNothing_whenNewJudgeIsBooked() throws Exception { // UC-04 extension
        assignJudge(admin, courtCase.getId(), judgeA.getId()).andExpect(status().isNoContent());
        LocalDateTime now = LocalDateTime.now(KARACHI).truncatedTo(ChronoUnit.MINUTES);
        Hearing free = hearing(judgeA, now.plusDays(3), HearingStatus.SCHEDULED);
        Hearing clashing = hearing(judgeA, now.plusDays(4), HearingStatus.PENDING);
        CourtCase other = newCase();
        hearingFor(other, judgeB, now.plusDays(4), HearingStatus.SCHEDULED); // judge B already booked then
        int historyBefore = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId()).size();

        assignJudge(admin, courtCase.getId(), judgeB.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.details.length()").value(1));
        em.flush();
        em.clear();

        JudgeAssignment current = judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(courtCase.getId()).orElseThrow();
        assertThat(current.getJudge().getId()).isEqualTo(judgeA.getId());
        assertThat(judgeAssignments.findByCourtCaseIdOrderByAssignedOnAscIdAsc(courtCase.getId())).hasSize(1);
        assertThat(judgeOf(free)).isEqualTo(judgeA.getId());     // even the non-clashing hearing stays
        assertThat(judgeOf(clashing)).isEqualTo(judgeA.getId());
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId())).hasSize(historyBefore);
    }

    @Test
    void reassign_toTheCurrentJudge_isA409() throws Exception {
        assignJudge(admin, courtCase.getId(), judgeA.getId()).andExpect(status().isNoContent());
        assignJudge(admin, courtCase.getId(), judgeA.getId()).andExpect(status().isConflict());
        assertThat(judgeAssignments.findByCourtCaseIdOrderByAssignedOnAscIdAsc(courtCase.getId())).hasSize(1);
    }

    @Test
    void assignJudge_validation() throws Exception { // UC-04 extension: invalid input -> 422
        mvc.perform(post(judgeUrl(courtCase.getId())).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details[0]").value("judgeId: is required"));
        assignJudge(admin, courtCase.getId(), 999_999L).andExpect(status().isUnprocessableEntity());
        assignJudge(admin, courtCase.getId(), lawyerA.getId()).andExpect(status().isUnprocessableEntity()); // wrong role
        UserAccount inactive = user("asg_judge_off", Role.JUDGE);
        inactive.setActive(false);
        users.save(inactive);
        assignJudge(admin, courtCase.getId(), inactive.getId()).andExpect(status().isUnprocessableEntity());
        assertThat(judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(courtCase.getId())).isEmpty();
    }

    @Test
    void assignJudge_unknownCaseIs404() throws Exception {
        assignJudge(admin, 999_999L, judgeA.getId()).andExpect(status().isNotFound());
    }

    @Test
    void assignJudge_adminOnly() throws Exception { // UC-04 role check
        for (UserAccount who : List.of(clerk, judgeA, lawyerA, ali)) {
            assignJudge(who, courtCase.getId(), judgeA.getId()).andExpect(status().isForbidden());
        }
        mvc.perform(post(judgeUrl(courtCase.getId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"judgeId\":" + judgeA.getId() + "}"))
                .andExpect(status().isUnauthorized());
        assertThat(judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(courtCase.getId())).isEmpty();
    }

    // ------------------------------------------------------------------ counsel

    @Test
    void assignCounsel_createsRepresentationAndHistory() throws Exception { // UC-04 main
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), lawyerA.getId()).andExpect(status().isNoContent());

        LegalRepresentation current = representations.findByCasePartyIdAndEndsOnIsNull(aliParty.getId()).orElseThrow();
        assertThat(current.getLawyer().getId()).isEqualTo(lawyerA.getId());
        assertThat(current.getStartsOn()).isEqualTo(TODAY);
        assertThat(representations.findByCasePartyIdAndEndsOnIsNull(khanParty.getId())).isEmpty();

        List<CaseHistoryEntry> entries = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId());
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getEventType()).isEqualTo(HistoryEventType.COUNSEL_ASSIGNED);
        assertThat(entries.get(0).getDescription()).contains("asg_lawyer_a", "asg_ali");

        mvc.perform(get("/api/me/cases").header("Authorization", bearer(lawyerA)))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void assignCounsel_replacesPreviousCounsel() throws Exception { // UC-04 rule: previous ends
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), lawyerA.getId()).andExpect(status().isNoContent());
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), lawyerB.getId()).andExpect(status().isNoContent());
        em.flush();
        em.clear();

        List<LegalRepresentation> all = representations.findAllByCaseId(courtCase.getId());
        assertThat(all).hasSize(2);
        assertThat(all).filteredOn(r -> r.getEndsOn() == null).singleElement()
                .satisfies(r -> assertThat(r.getLawyer().getId()).isEqualTo(lawyerB.getId()));
        assertThat(all).filteredOn(r -> r.getEndsOn() != null).singleElement()
                .satisfies(r -> assertThat(r.getEndsOn()).isEqualTo(TODAY));
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(lawyerA)))
                .andExpect(jsonPath("$.length()").value(0)); // lost access when counsel changed
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId())).hasSize(2);
    }

    @Test
    void assignCounsel_sameLawyerAgainIs409() throws Exception {
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), lawyerA.getId()).andExpect(status().isNoContent());
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), lawyerA.getId()).andExpect(status().isConflict());
        assertThat(representations.findAllByCaseId(courtCase.getId())).hasSize(1);
    }

    @Test
    void assignCounsel_validation() throws Exception { // UC-04 extension -> 422
        CourtCase other = newCase();
        CaseParty foreign = newParty(other, ali, PartyRole.PLAINTIFF);

        assignCounsel(admin, courtCase.getId(), foreign.getId(), lawyerA.getId()).andExpect(status().isUnprocessableEntity());
        assignCounsel(admin, courtCase.getId(), 999_999L, lawyerA.getId()).andExpect(status().isUnprocessableEntity());
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), 999_999L).andExpect(status().isUnprocessableEntity());
        assignCounsel(admin, courtCase.getId(), aliParty.getId(), judgeA.getId()).andExpect(status().isUnprocessableEntity());
        mvc.perform(post(counselUrl(courtCase.getId())).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.details.length()").value(2));
        assertThat(representations.findAllByCaseId(courtCase.getId())).isEmpty();
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(courtCase.getId())).isEmpty();
    }

    @Test
    void assignCounsel_unknownCaseIs404_andAdminOnly() throws Exception {
        assignCounsel(admin, 999_999L, aliParty.getId(), lawyerA.getId()).andExpect(status().isNotFound());
        for (UserAccount who : List.of(clerk, judgeA, lawyerA, ali)) {
            assignCounsel(who, courtCase.getId(), aliParty.getId(), lawyerA.getId()).andExpect(status().isForbidden());
        }
        assertThat(representations.findAllByCaseId(courtCase.getId())).isEmpty();
    }

    // ------------------------------------------------------------------ helpers

    private org.springframework.test.web.servlet.ResultActions assignJudge(UserAccount by, Long caseId, Long judgeId)
            throws Exception {
        return mvc.perform(post(judgeUrl(caseId)).header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON).content("{\"judgeId\":" + judgeId + "}"));
    }

    private org.springframework.test.web.servlet.ResultActions assignCounsel(UserAccount by, Long caseId,
            Long casePartyId, Long lawyerId) throws Exception {
        return mvc.perform(post(counselUrl(caseId)).header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"casePartyId\":" + casePartyId + ",\"lawyerId\":" + lawyerId + "}"));
    }

    private static String judgeUrl(Long caseId) {
        return "/api/cases/" + caseId + "/assignments/judge";
    }

    private static String counselUrl(Long caseId) {
        return "/api/cases/" + caseId + "/assignments/counsel";
    }

    private Long judgeOf(Hearing h) {
        return hearings.findById(h.getId()).orElseThrow().getJudge().getId();
    }

    private Hearing hearing(UserAccount judge, LocalDateTime at, HearingStatus status) {
        return hearingFor(courtCase, judge, at, status);
    }

    private Hearing hearingFor(CourtCase forCase, UserAccount judge, LocalDateTime at, HearingStatus status) {
        Hearing h = new Hearing();
        h.setHearingNumber("HA-" + SEQ.incrementAndGet() + "-" + (System.nanoTime() % 100_000_000L));
        h.setCourtCase(forCase);
        h.setJudge(judge);
        h.setScheduledAt(at);
        h.setStatus(status);
        return hearings.saveAndFlush(h);
    }

    private CourtCase newCase() {
        CourtCase c = new CourtCase();
        c.setCaseNumber("ASG-" + SEQ.incrementAndGet() + "-" + (System.nanoTime() % 100_000_000L));
        c.setCaseType("CIVIL");
        c.setTitle("Assignment test case");
        c.setFilingDate(TODAY);
        c.setCurrentStatus(CaseStatus.FILED);
        c.setRegisteredBy(clerk);
        return courtCases.save(c);
    }

    private CaseParty newParty(CourtCase c, UserAccount litigant, PartyRole role) {
        CaseParty p = new CaseParty();
        p.setCourtCase(c);
        p.setLitigant(litigant);
        p.setPartyRole(role);
        p.setJoinedOn(TODAY);
        return parties.save(p);
    }

    private UserAccount user(String username, Role role) {
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash("not-used-in-these-tests");
        u.setDisplayName(username);
        u.setRole(role);
        u.setActive(true);
        return users.save(u);
    }

    private String bearer(UserAccount u) {
        return "Bearer " + jwt.generateToken(u.getId(), u.getRole());
    }
}
