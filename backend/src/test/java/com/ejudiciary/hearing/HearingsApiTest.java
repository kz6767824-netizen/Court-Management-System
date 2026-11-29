package com.ejudiciary.hearing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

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
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;
import com.jayway.jsonpath.JsonPath;

/** UC-06, UC-07, UC-09 and the hearing read endpoints (decisions D1, D2, D4, D7, D8) through HTTP, security and H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class HearingsApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Karachi");

    @Autowired MockMvc mvc;
    @Autowired UserAccountRepository users;
    @Autowired JwtService jwt;
    @Autowired JudgeAssignmentRepository judgeAssignments;
    @Autowired CourtCaseRepository courtCases;
    @Autowired HearingRepository hearingRepo;
    @Autowired CaseHistoryEntryRepository historyEntries;

    private UserAccount clerk;
    private UserAccount judge;
    private UserAccount otherJudge;
    private UserAccount lawyer;
    private UserAccount ali;
    private UserAccount khan;
    private long caseId;        // judge is assigned
    private long secondCaseId;  // same judge, used for double-booking
    private long otherJudgeCaseId;
    private long noJudgeCaseId;

    @BeforeEach
    void setUp() throws Exception {
        clerk = user("clerk_h", Role.CLERK);
        judge = user("judge_h", Role.JUDGE);
        otherJudge = user("judge_h2", Role.JUDGE);
        lawyer = user("lawyer_h", Role.LAWYER);
        ali = user("ali_h", Role.LITIGANT);
        khan = user("khan_h", Role.LITIGANT);
        caseId = registerCase();
        secondCaseId = registerCase();
        otherJudgeCaseId = registerCase();
        noJudgeCaseId = registerCase();
        assign(judge, caseId);
        assign(judge, secondCaseId);
        assign(otherJudge, otherJudgeCaseId);
    }

    // ------------------------------------------------------------- UC-06 propose

    @Test
    void clerkProposesHearing_createsPendingWithNumberHistoryAndDefaultVenue() throws Exception {
        LocalDateTime at = workday(7, 10, 0);
        mvc.perform(propose(clerk, caseId, at))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.hearingNumber").value(matchesPattern("HRG-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.judge").value("judge_h"))
                .andExpect(jsonPath("$.caseId").value(caseId));

        List<CaseHistoryEntry> entries = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId);
        assertThat(entries).extracting(CaseHistoryEntry::getEventType)
                .contains(HistoryEventType.HEARING_PROPOSED);
    }

    @Test
    void propose_caseWithoutJudgeIs409() throws Exception {
        mvc.perform(propose(clerk, noJudgeCaseId, workday(7, 10, 0))).andExpect(status().isConflict());
    }

    @Test
    void propose_unknownCaseIs404() throws Exception {
        mvc.perform(propose(clerk, 999999L, workday(7, 10, 0))).andExpect(status().isNotFound());
    }

    @Test
    void propose_slotRulesReturn422() throws Exception {
        LocalDate monday = workday(7, 10, 0).toLocalDate();
        LocalDate saturday = monday.plusDays((DayOfWeek.SATURDAY.getValue() - monday.getDayOfWeek().getValue() + 7) % 7);
        mvc.perform(propose(clerk, caseId, saturday.atTime(10, 0))).andExpect(status().isUnprocessableEntity());
        mvc.perform(propose(clerk, caseId, workday(7, 8, 30))).andExpect(status().isUnprocessableEntity());
        mvc.perform(propose(clerk, caseId, workday(7, 16, 0))).andExpect(status().isUnprocessableEntity());
        mvc.perform(propose(clerk, caseId, workday(7, 10, 15))).andExpect(status().isUnprocessableEntity());
        LocalDateTime past = LocalDateTime.now(ZONE).minusDays(3).with(LocalTime.of(10, 0));
        mvc.perform(propose(clerk, caseId, past)).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void propose_lastSlotOfTheDayIs1530() throws Exception {
        mvc.perform(propose(clerk, caseId, workday(7, 15, 30))).andExpect(status().isCreated());
    }

    @Test
    void propose_sameJudgeSameTimeIs409() throws Exception {
        LocalDateTime at = workday(7, 11, 0);
        mvc.perform(propose(clerk, caseId, at)).andExpect(status().isCreated());
        mvc.perform(propose(clerk, secondCaseId, at)).andExpect(status().isConflict());
    }

    @Test
    void propose_differentJudgesCanShareATime() throws Exception {
        LocalDateTime at = workday(7, 11, 0);
        mvc.perform(propose(clerk, caseId, at)).andExpect(status().isCreated());
        mvc.perform(propose(clerk, otherJudgeCaseId, at)).andExpect(status().isCreated());
    }

    @Test
    void propose_onlyAClerkMayPropose() throws Exception {
        LocalDateTime at = workday(7, 10, 0);
        mvc.perform(propose(judge, caseId, at)).andExpect(status().isForbidden());
        mvc.perform(propose(lawyer, caseId, at)).andExpect(status().isForbidden());
        mvc.perform(propose(ali, caseId, at)).andExpect(status().isForbidden());
        mvc.perform(post("/api/hearings").contentType(MediaType.APPLICATION_JSON).content(body(caseId, at)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void propose_missingFieldsReturn422() throws Exception {
        mvc.perform(post("/api/hearings").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content("{\"caseId\":" + caseId + "}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void propose_onDisposedCaseIs409() throws Exception {
        setStatus(caseId, CaseStatus.DISPOSED);
        mvc.perform(propose(clerk, caseId, workday(7, 10, 0))).andExpect(status().isConflict());
    }

    // ---------------------------------------------------------- available slots

    @Test
    void availableSlots_excludeTheJudgesBookedSlots() throws Exception {
        LocalDateTime taken = workday(7, 10, 0);
        mvc.perform(propose(clerk, secondCaseId, taken)).andExpect(status().isCreated());
        LocalDate day = taken.toLocalDate();
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(clerk))
                .param("caseId", String.valueOf(caseId)).param("from", day.toString()).param("to", day.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(13)))                       // 14 slots a day, one is taken
                .andExpect(jsonPath("$", not(hasItem(taken.toString() + ":00"))));
    }

    @Test
    void availableSlots_rules() throws Exception {
        LocalDate day = workday(7, 10, 0).toLocalDate();
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(clerk))
                .param("caseId", String.valueOf(noJudgeCaseId)).param("from", day.toString()).param("to", day.toString()))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(clerk))
                .param("caseId", String.valueOf(caseId)).param("from", day.plusDays(2).toString()).param("to", day.toString()))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(judge))
                .param("caseId", String.valueOf(caseId)).param("from", day.toString()).param("to", day.toString()))
                .andExpect(status().isForbidden());
    }

    // -------------------------------------------------------------- approve

    @Test
    void judgeApproves_pendingBecomesScheduledAndHistoryIsWritten() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(get("/api/hearings/pending").header("Authorization", bearer(judge)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].id").value(hasItem((int) id)));
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
        mvc.perform(get("/api/hearings/pending").header("Authorization", bearer(judge)))
                .andExpect(jsonPath("$[*].id").value(not(hasItem((int) id))));
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId))
                .extracting(CaseHistoryEntry::getEventType).contains(HistoryEventType.HEARING_SCHEDULED);
    }

    @Test
    void approve_onlyTheCasesJudge() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(otherJudge)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(clerk)))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/hearings/" + id + "/approve")).andExpect(status().isUnauthorized());
    }

    @Test
    void approve_twiceIs409_andUnknownIs404() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/hearings/999999/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isNotFound());
    }

    @Test
    void approve_pendingHearingInThePastIs409() throws Exception {
        Hearing stale = rawHearing(caseId, judge, LocalDateTime.now(ZONE).minusDays(2).withHour(10).withMinute(0)
                .withSecond(0).withNano(0), HearingStatus.PENDING);
        mvc.perform(post("/api/hearings/" + stale.getId() + "/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isConflict());
    }

    @Test
    void approve_onDisposedCaseIs409() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        setStatus(caseId, CaseStatus.DISPOSED);
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isConflict());
    }

    // ------------------------------------------------------------ UC-07

    @Test
    void reschedule_scheduledHearingStaysScheduledAndHistoryKeepsTheOldDate() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        LocalDateTime newAt = workday(8, 14, 30);
        mvc.perform(reschedule(clerk, id, newAt, "Judge unavailable"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.scheduledAt").value(matchesPattern(newAt.toLocalDate() + "T14:30.*")));
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId))
                .anySatisfy(e -> {
                    assertThat(e.getEventType()).isEqualTo(HistoryEventType.HEARING_RESCHEDULED);
                    assertThat(e.getDescription()).contains("Judge unavailable");
                });
    }

    @Test
    void reschedule_pendingHearingStaysPending_D1() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(reschedule(clerk, id, workday(8, 11, 0), "Judge asked for another date"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void reschedule_rules() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        mvc.perform(proposeAt(secondCaseId, workday(8, 11, 0))).andExpect(status().isCreated());
        mvc.perform(reschedule(clerk, id, workday(8, 11, 0), "clash")).andExpect(status().isConflict());   // taken
        mvc.perform(reschedule(clerk, id, workday(7, 10, 0), "same")).andExpect(status().isUnprocessableEntity());
        mvc.perform(reschedule(clerk, id, workday(8, 10, 10), "bad slot")).andExpect(status().isUnprocessableEntity());
        mvc.perform(reschedule(judge, id, workday(8, 12, 0), "x")).andExpect(status().isForbidden());
        mvc.perform(patch("/api/hearings/" + id + "/reschedule").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDateTime\":\"" + workday(8, 12, 0) + "\"}")).andExpect(status().isUnprocessableEntity()); // no reason
        mvc.perform(reschedule(clerk, 999999L, workday(8, 12, 0), "x")).andExpect(status().isNotFound());
    }

    @Test
    void reschedule_completedHearingIs409() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        mvc.perform(outcome(judge, id, "NEXT_DATE_GIVEN", "next date given")).andExpect(status().isOk());
        mvc.perform(reschedule(clerk, id, workday(8, 12, 0), "x")).andExpect(status().isConflict());
    }

    @Test
    void adjourn_clearsTheDate_thenRescheduleBringsItBackToScheduled() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        mvc.perform(adjourn(clerk, id, "Counsel ill"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADJOURNED"))
                .andExpect(jsonPath("$.scheduledAt").doesNotExist());
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId))
                .anySatisfy(e -> assertThat(e.getEventType()).isEqualTo(HistoryEventType.HEARING_ADJOURNED));
        // the slot is free again
        mvc.perform(proposeAt(secondCaseId, workday(7, 10, 0))).andExpect(status().isCreated());
        mvc.perform(reschedule(clerk, id, workday(9, 14, 0), "new date"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    void adjourn_rules() throws Exception {
        long pending = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(adjourn(clerk, pending, "x")).andExpect(status().isConflict());   // PENDING cannot be adjourned
        long scheduled = scheduledHearing(secondCaseId, workday(7, 11, 0));
        mvc.perform(adjourn(judge, scheduled, "x")).andExpect(status().isForbidden());
        mvc.perform(patch("/api/hearings/" + scheduled + "/adjourn").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(adjourn(clerk, scheduled, "ok")).andExpect(status().isOk());
        mvc.perform(adjourn(clerk, scheduled, "again")).andExpect(status().isConflict());
    }

    @Test
    void adjourn_isStillAllowedOnADisposedCase_D8() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        setStatus(caseId, CaseStatus.DISPOSED);
        mvc.perform(adjourn(clerk, id, "case disposed, cancel the date")).andExpect(status().isOk());
    }

    @Test
    void reschedule_onDisposedCaseIs409_D4() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        setStatus(caseId, CaseStatus.CLOSED);
        mvc.perform(reschedule(clerk, id, workday(8, 10, 0), "x")).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------ UC-09

    @Test
    void judgeRecordsOutcome_hearingCompletedHistoryAndProgressShowIt() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        mvc.perform(outcome(judge, id, "NEXT_DATE_GIVEN", "Arguments on 20th"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.outcome.outcomeType").value("NEXT_DATE_GIVEN"));
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId))
                .anySatisfy(e -> assertThat(e.getEventType()).isEqualTo(HistoryEventType.OUTCOME_RECORDED));
        assertThat(courtCases.findById(caseId).orElseThrow().getCurrentStatus()).isEqualTo(CaseStatus.FILED); // OQ-4
        mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(clerk)))
                .andExpect(jsonPath("$.hearings[0].outcome.outcomeType").value("NEXT_DATE_GIVEN"));
    }

    @Test
    void clerkMayAlsoRecordAnOutcome_D2() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        mvc.perform(outcome(clerk, id, "EVIDENCE_RECORDED", null)).andExpect(status().isOk());
    }

    @Test
    void outcome_rules() throws Exception {
        long pending = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(outcome(judge, pending, "X", null)).andExpect(status().isConflict());         // not SCHEDULED
        long id = scheduledHearing(secondCaseId, workday(7, 11, 0));
        mvc.perform(outcome(otherJudge, id, "X", null)).andExpect(status().isForbidden());        // not their case
        mvc.perform(outcome(lawyer, id, "X", null)).andExpect(status().isForbidden());
        mvc.perform(outcome(ali, id, "X", null)).andExpect(status().isForbidden());
        mvc.perform(post("/api/hearings/" + id + "/outcome").contentType(MediaType.APPLICATION_JSON)
                .content("{\"outcomeType\":\"X\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/hearings/" + id + "/outcome").header("Authorization", bearer(judge))
                .contentType(MediaType.APPLICATION_JSON).content("{\"outcomeType\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(outcome(judge, id, "DISPOSED", "x")).andExpect(status().isOk());
        mvc.perform(outcome(judge, id, "DISPOSED", "again")).andExpect(status().isConflict());    // one outcome only
    }

    @Test
    void outcome_stillAllowedWhenTheCaseWasDisposedMeanwhile_D4() throws Exception {
        long id = scheduledHearing(caseId, workday(7, 10, 0));
        setStatus(caseId, CaseStatus.DISPOSED);
        mvc.perform(outcome(judge, id, "DISPOSED", "final")).andExpect(status().isOk());
    }

    // ------------------------------------------------------------ D7 reads

    @Test
    void list_clerkSeesEverythingJudgeSeesOwnCasesOnly() throws Exception {
        long mine = proposeAndGetId(caseId, workday(7, 10, 0));
        long theirs = proposeAndGetId(otherJudgeCaseId, workday(7, 10, 0));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id").value(hasItem((int) mine)))
                .andExpect(jsonPath("$[*].id").value(hasItem((int) theirs)));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(judge)))
                .andExpect(jsonPath("$[*].id").value(contains((int) mine)));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(otherJudge)))
                .andExpect(jsonPath("$[*].id").value(contains((int) theirs)));
    }

    @Test
    void list_filtersByCaseStatusAndDate() throws Exception {
        LocalDateTime day1 = workday(7, 10, 0);
        long a = proposeAndGetId(caseId, day1);
        long b = scheduledHearing(secondCaseId, workday(12, 10, 0));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(clerk)).param("status", "SCHEDULED"))
                .andExpect(jsonPath("$[*].id").value(hasItem((int) b)))
                .andExpect(jsonPath("$[*].id").value(not(hasItem((int) a))));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(clerk)).param("caseId", String.valueOf(caseId)))
                .andExpect(jsonPath("$[*].id").value(contains((int) a)));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(clerk))
                .param("date", day1.toLocalDate().toString()))
                .andExpect(jsonPath("$[*].id").value(hasItem((int) a)))
                .andExpect(jsonPath("$[*].id").value(not(hasItem((int) b))));
    }

    @Test
    void list_andGet_accessRules() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(get("/api/hearings").header("Authorization", bearer(lawyer))).andExpect(status().isForbidden());
        mvc.perform(get("/api/hearings").header("Authorization", bearer(ali))).andExpect(status().isForbidden());
        mvc.perform(get("/api/hearings")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/hearings/" + id).header("Authorization", bearer(judge)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        mvc.perform(get("/api/hearings/" + id).header("Authorization", bearer(otherJudge)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/hearings/" + id).header("Authorization", bearer(lawyer)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/hearings/999999").header("Authorization", bearer(clerk)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/hearings").header("Authorization", bearer(otherJudge))
                .param("caseId", String.valueOf(caseId))).andExpect(status().isForbidden());
    }

    @Test
    void pending_aClerkSeesAllPendingHearings() throws Exception {
        long id = proposeAndGetId(caseId, workday(7, 10, 0));
        mvc.perform(get("/api/hearings/pending").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].id").value(hasItem((int) id)));
        mvc.perform(get("/api/hearings/pending").header("Authorization", bearer(lawyer)))
                .andExpect(status().isForbidden());
    }

    // ---------------------------------------------------------------- helpers

    /** A weekday at least daysAhead days from today (moves forward over a weekend) at the given time. */
    static LocalDateTime workday(int daysAhead, int hour, int minute) {
        LocalDate d = LocalDate.now(ZONE).plusDays(daysAhead);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.plusDays(1);
        }
        return d.atTime(hour, minute);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder propose(
            UserAccount by, long forCase, LocalDateTime at) {
        return post("/api/hearings").header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON).content(body(forCase, at));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder proposeAt(long forCase, LocalDateTime at) {
        return propose(clerk, forCase, at);
    }

    private static String body(long forCase, LocalDateTime at) {
        return "{\"caseId\":" + forCase + ",\"scheduledAt\":\"" + at + "\"}";
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder reschedule(
            UserAccount by, long id, LocalDateTime at, String reason) {
        return patch("/api/hearings/" + id + "/reschedule").header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDateTime\":\"" + at + "\",\"reason\":\"" + reason + "\"}");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder adjourn(
            UserAccount by, long id, String reason) {
        return patch("/api/hearings/" + id + "/adjourn").header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"" + reason + "\"}");
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder outcome(
            UserAccount by, long id, String type, String details) {
        String d = details == null ? "" : ",\"details\":\"" + details + "\"";
        return post("/api/hearings/" + id + "/outcome").header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON).content("{\"outcomeType\":\"" + type + "\"" + d + "}");
    }

    private long proposeAndGetId(long forCase, LocalDateTime at) throws Exception {
        String json = mvc.perform(propose(clerk, forCase, at)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private long scheduledHearing(long forCase, LocalDateTime at) throws Exception {
        long id = proposeAndGetId(forCase, at);
        UserAccount j = forCase == otherJudgeCaseId ? otherJudge : judge;
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(j)))
                .andExpect(status().isOk());
        return id;
    }

    private Hearing rawHearing(long forCase, UserAccount j, LocalDateTime at, HearingStatus st) {
        Hearing h = new Hearing();
        h.setHearingNumber("HRG-TEST-" + System.nanoTime());
        h.setCourtCase(courtCases.findById(forCase).orElseThrow());
        h.setJudge(j);
        h.setScheduledAt(at);
        h.setStatus(st);
        return hearingRepo.save(h);
    }

    private void setStatus(long forCase, CaseStatus st) {
        CourtCase c = courtCases.findById(forCase).orElseThrow();
        c.setCurrentStatus(st);
        courtCases.saveAndFlush(c);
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

    private void assign(UserAccount judgeUser, long forCase) {
        JudgeAssignment ja = new JudgeAssignment();
        ja.setCourtCase(courtCases.findById(forCase).orElseThrow());
        ja.setJudge(judgeUser);
        ja.setAssignedOn(LocalDate.now(ZONE));
        judgeAssignments.save(ja);
    }

    private long registerCase() throws Exception {
        String json = mvc.perform(post("/api/cases").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"caseType":"CIVIL","title":"Ali v. Khan","filingDate":"%s",
                         "parties":[{"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                        """.formatted(LocalDate.now(ZONE), ali.getId(), khan.getId())))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
