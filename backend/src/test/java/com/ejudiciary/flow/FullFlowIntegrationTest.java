package com.ejudiciary.flow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.domain.AdminProfile;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.AdminProfileRepository;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.jayway.jsonpath.JsonPath;

/**
 * End-to-end tests over the real HTTP layer, security, services and H2 (all modules together).
 * Users are created through POST /api/users and log in through POST /api/auth/login, so the tokens are real.
 *
 * UC-01 login, UC-12 create users, UC-02 register case, UC-04 assign judge and counsel, UC-06 schedule and approve,
 * UC-07 adjourn and reschedule, UC-08 cause list, UC-09 record outcome, UC-05 update status, UC-10 view progress.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FullFlowIntegrationTest {

    private static final ZoneId KARACHI = ZoneId.of("Asia/Karachi");
    private static final String PASSWORD = "Password123!";

    @Autowired MockMvc mvc;
    @Autowired PasswordEncoder encoder;
    @Autowired UserAccountRepository users;
    @Autowired AdminProfileRepository adminProfiles;
    @Autowired HearingRepository hearings;
    @Autowired CaseHistoryEntryRepository historyEntries;

    private final Map<Role, String> token = new EnumMap<>(Role.class);   // one logged-in user per role
    private String judge2Token;                                          // a judge who is NOT assigned
    private String outsiderToken;                                        // a litigant who is NOT a party
    private long clerkId;
    private long judgeId;
    private long judge2Id;
    private long lawyer1Id;
    private long lawyer2Id;
    private long aliId;
    private long khanId;
    private long outsiderId;

    @BeforeEach
    void createUsersThroughTheApi() throws Exception { // UC-01 + UC-12
        // The only account that cannot come from the API is the very first admin.
        UserAccount admin = new UserAccount();
        admin.setUsername("flow_admin");
        admin.setPasswordHash(encoder.encode(PASSWORD));
        admin.setDisplayName("Flow Admin");
        admin.setRole(Role.ADMIN);
        admin.setActive(true);
        admin = users.save(admin);
        AdminProfile profile = new AdminProfile();
        profile.setUserId(admin.getId());
        profile.setAdminId("A-FLOW-0");
        adminProfiles.save(profile);
        token.put(Role.ADMIN, login("flow_admin", Role.ADMIN));

        clerkId = createUser("flow_clerk", "Clerk Flow", "CLERK", "\"employeeId\":\"E-FLOW-1\"");
        judgeId = createUser("flow_judge", "Justice Flow", "JUDGE",
                "\"judgeNumber\":\"J-FLOW-1\",\"designation\":\"District Judge\",\"courtroomNo\":\"7\"");
        judge2Id = createUser("flow_judge2", "Justice Other", "JUDGE", "\"judgeNumber\":\"J-FLOW-2\"");
        lawyer1Id = createUser("flow_lawyer1", "Adv. Lawyer One", "LAWYER", "\"barNumber\":\"B-FLOW-1\"");
        lawyer2Id = createUser("flow_lawyer2", "Adv. Lawyer Two", "LAWYER", "\"barNumber\":\"B-FLOW-2\"");
        aliId = createUser("flow_ali", "Ali Plaintiff", "LITIGANT",
                "\"litigantNumber\":\"L-FLOW-1\",\"nationalId\":\"NID-FLOW-1\"");
        khanId = createUser("flow_khan", "Khan Defendant", "LITIGANT",
                "\"litigantNumber\":\"L-FLOW-2\",\"nationalId\":\"NID-FLOW-2\"");
        outsiderId = createUser("flow_outsider", "Outsider Litigant", "LITIGANT",
                "\"litigantNumber\":\"L-FLOW-3\",\"nationalId\":\"NID-FLOW-3\"");

        token.put(Role.CLERK, login("flow_clerk", Role.CLERK));
        token.put(Role.JUDGE, login("flow_judge", Role.JUDGE));
        token.put(Role.LAWYER, login("flow_lawyer1", Role.LAWYER));
        token.put(Role.LITIGANT, login("flow_ali", Role.LITIGANT));
        judge2Token = login("flow_judge2", Role.JUDGE);
        outsiderToken = login("flow_outsider", Role.LITIGANT);
    }

    // =================================================================================== the whole flow

    @Test
    void registerAssignScheduleApproveCauseListOutcomeAdjournStatusThenLitigantSeesProgress() throws Exception {
        LocalDate day1 = monday(210);          // far ahead so it cannot clash with other tests' data
        LocalDate day2 = day1.plusDays(1);     // Tuesday
        LocalDate day3 = day1.plusDays(2);     // Wednesday

        // ---- UC-02 clerk registers a case with two parties
        String created = mvc.perform(post("/api/cases").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"caseType":"CIVIL","title":"Ali v. Khan","description":"Flow test",
                         "filingDate":"%s","parties":[
                           {"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                        """.formatted(LocalDate.now(KARACHI), aliId, khanId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caseNumber").value(matchesPattern("CASE-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.status").value("FILED"))
                .andReturn().getResponse().getContentAsString();
        long caseId = longAt(created, "$.id");

        // a litigant who is not a party cannot read the case
        mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", outsiderToken))
                .andExpect(status().isForbidden());

        // ---- UC-04 admin assigns the judge and one lawyer per party
        String adminView = mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(Role.ADMIN)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.judge").value(nullValue()))
                .andReturn().getResponse().getContentAsString();
        long aliParty = longAt(adminView, "$.parties[?(@.name=='Ali Plaintiff')].id");
        long khanParty = longAt(adminView, "$.parties[?(@.name=='Khan Defendant')].id");

        // no judge yet: the clerk cannot schedule (409)
        mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.atTime(9, 0))))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/cases/" + caseId + "/assignments/judge").header("Authorization", bearer(Role.ADMIN))
                .contentType(MediaType.APPLICATION_JSON).content("{\"judgeId\":" + judgeId + "}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/cases/" + caseId + "/assignments/counsel").header("Authorization", bearer(Role.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"casePartyId\":" + aliParty + ",\"lawyerId\":" + lawyer1Id + "}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/cases/" + caseId + "/assignments/counsel").header("Authorization", bearer(Role.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"casePartyId\":" + khanParty + ",\"lawyerId\":" + lawyer2Id + "}"))
                .andExpect(status().isNoContent());

        // ---- UC-06 clerk reads the free slots and proposes two hearings on day 1
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(Role.CLERK))
                .param("caseId", String.valueOf(caseId)).param("from", day1.toString()).param("to", day1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(14)))
                .andExpect(jsonPath("$[0]").value(matchesPattern(day1 + "T09:00(:00)?")))
                .andExpect(jsonPath("$[13]").value(matchesPattern(day1 + "T15:30(:00)?")));

        String h1Json = mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.atTime(9, 0))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.hearingNumber").value(matchesPattern("HRG-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.venue").value("Courtroom 7"))      // default from the judge's profile
                .andExpect(jsonPath("$.judge").value("Justice Flow"))
                .andReturn().getResponse().getContentAsString();
        long h1 = longAt(h1Json, "$.id");
        String h1Number = JsonPath.read(h1Json, "$.hearingNumber");
        String h2Json = mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.atTime(9, 30))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long h2 = longAt(h2Json, "$.id");
        String h2Number = JsonPath.read(h2Json, "$.hearingNumber");

        // the same judge and time again is a double booking (409), and the taken slots are no longer offered
        mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.atTime(9, 0))))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(Role.CLERK))
                .param("caseId", String.valueOf(caseId)).param("from", day1.toString()).param("to", day1.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(12)))
                .andExpect(jsonPath("$[0]").value(matchesPattern(day1 + "T10:00(:00)?")));
        // slot rules: Saturday and a time that is not on the 30-minute grid are 422
        mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.plusDays(5).atTime(10, 0))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.atTime(10, 15))))
                .andExpect(status().isUnprocessableEntity());

        // ---- UC-06 the judge sees both under /pending and approves them
        mvc.perform(get("/api/hearings/pending").header("Authorization", bearer(Role.JUDGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].id").value(contains((int) h1, (int) h2)));
        mvc.perform(get("/api/hearings/pending").header("Authorization", judge2Token))   // other judge: nothing
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(post("/api/hearings/" + h1 + "/approve").header("Authorization", judge2Token))
                .andExpect(status().isForbidden());                                          // not their case
        mvc.perform(post("/api/hearings/" + h1 + "/approve").header("Authorization", bearer(Role.JUDGE)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
        mvc.perform(post("/api/hearings/" + h2 + "/approve").header("Authorization", bearer(Role.JUDGE)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
        mvc.perform(post("/api/hearings/" + h1 + "/approve").header("Authorization", bearer(Role.JUDGE)))
                .andExpect(status().isConflict());                                           // already approved
        mvc.perform(get("/api/hearings/pending").header("Authorization", bearer(Role.JUDGE)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        // ---- UC-08 the clerk generates the cause list for day 1 and publishes it
        String listJson = mvc.perform(post("/api/cause-lists").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("{\"date\":\"" + day1 + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.listNumber").value(matchesPattern("CL-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.entries", hasSize(2)))
                .andExpect(jsonPath("$.entries[*].sequenceNumber").value(contains(1, 2)))
                .andExpect(jsonPath("$.entries[*].hearing.hearingNumber").value(contains(h1Number, h2Number)))
                .andReturn().getResponse().getContentAsString();
        long listId = longAt(listJson, "$.id");

        // an unpublished list is invisible to everyone except the clerk
        mvc.perform(get("/api/cause-lists").header("Authorization", bearer(Role.LITIGANT)).param("date", day1.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/cause-lists").header("Authorization", bearer(Role.CLERK)).param("date", day1.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        // generating again before publishing rebuilds the SAME list (D3)
        mvc.perform(post("/api/cause-lists").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("{\"date\":\"" + day1 + "\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value((int) listId))
                .andExpect(jsonPath("$.entries", hasSize(2)));

        mvc.perform(post("/api/cause-lists/" + listId + "/publish").header("Authorization", bearer(Role.CLERK)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.published").value(true))
                .andExpect(jsonPath("$.entries", hasSize(2)));
        mvc.perform(post("/api/cause-lists/" + listId + "/publish").header("Authorization", bearer(Role.CLERK)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/cause-lists").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("{\"date\":\"" + day1 + "\"}"))
                .andExpect(status().isConflict());

        // the litigant and the lawyer now read the published list
        for (Role reader : List.of(Role.LITIGANT, Role.LAWYER)) {
            mvc.perform(get("/api/cause-lists").header("Authorization", bearer(reader)).param("date", day1.toString()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].id").value((int) listId))
                    .andExpect(jsonPath("$[0].published").value(true))
                    .andExpect(jsonPath("$[0].entries[*].hearing.hearingNumber").value(contains(h1Number, h2Number)))
                    .andExpect(jsonPath("$[0].entries[0].hearing.caseNumber").value(matchesPattern("CASE-\\d{4}-\\d{4}")));
        }

        // a third hearing is proposed on day 3 and stays PENDING (hidden from the parties)
        String h3Json = mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day3.atTime(9, 0))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        long h3 = longAt(h3Json, "$.id");
        mvc.perform(post("/api/hearings/" + h3 + "/outcome").header("Authorization", bearer(Role.JUDGE))
                .contentType(MediaType.APPLICATION_JSON).content("{\"outcomeType\":\"DISPOSED\"}"))
                .andExpect(status().isConflict());                                           // PENDING has no outcome

        // ---- UC-09 the judge records the outcome of hearing 1
        mvc.perform(post("/api/hearings/" + h1 + "/outcome").header("Authorization", bearer(Role.JUDGE))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"outcomeType\":\"NEXT_DATE_GIVEN\",\"details\":\"Arguments heard, next date to follow\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.outcome.outcomeType").value("NEXT_DATE_GIVEN"));
        mvc.perform(post("/api/hearings/" + h1 + "/outcome").header("Authorization", bearer(Role.JUDGE))
                .contentType(MediaType.APPLICATION_JSON).content("{\"outcomeType\":\"DISPOSED\"}"))
                .andExpect(status().isConflict());                                           // one outcome per hearing
        // a completed hearing keeps its slot (D10): it is not offered again and cannot be double-booked
        mvc.perform(get("/api/hearings/available-slots").header("Authorization", bearer(Role.CLERK))
                .param("caseId", String.valueOf(caseId)).param("from", day1.toString()).param("to", day1.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*]").value(not(hasItem(matchesPattern(day1 + "T09:00(:00)?")))));
        mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, day1.atTime(9, 0))))
                .andExpect(status().isConflict());

        // ---- UC-07 the clerk adjourns hearing 2, then reschedules it to day 2
        mvc.perform(patch("/api/hearings/" + h2 + "/adjourn").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Judge unavailable\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADJOURNED"))
                .andExpect(jsonPath("$.scheduledAt").value(nullValue()));
        mvc.perform(patch("/api/hearings/" + h2 + "/reschedule").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDateTime\":\"" + day2.atTime(10, 0) + "\",\"reason\":\"New date agreed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.scheduledAt").value(matchesPattern(day2 + "T10:00(:00)?")));
        mvc.perform(patch("/api/hearings/" + h1 + "/reschedule").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newDateTime\":\"" + day2.atTime(11, 0) + "\",\"reason\":\"Too late\"}"))
                .andExpect(status().isConflict());                                           // COMPLETED is final

        // ---- UC-05 the clerk moves the case to IN_PROGRESS
        mvc.perform(get("/api/cases/" + caseId + "/allowed-transitions").header("Authorization", bearer(Role.CLERK)))
                .andExpect(status().isOk()).andExpect(jsonPath("$").value(hasItem("IN_PROGRESS")));
        mvc.perform(patch("/api/cases/" + caseId + "/status").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newStatus\":\"CLOSED\",\"reason\":\"Not allowed from FILED\"}"))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/cases/" + caseId + "/status").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newStatus\":\"IN_PROGRESS\",\"reason\":\"Hearings have started\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        // ---- UC-10 the litigant opens the progress view
        List<String> expectedHistory = List.of("REGISTRATION", "JUDGE_ASSIGNED", "COUNSEL_ASSIGNED", "COUNSEL_ASSIGNED",
                "HEARING_PROPOSED", "HEARING_PROPOSED", "HEARING_SCHEDULED", "HEARING_SCHEDULED", "HEARING_PROPOSED",
                "OUTCOME_RECORDED", "HEARING_ADJOURNED", "HEARING_RESCHEDULED", "STATUS_UPDATE");

        String progress = mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(Role.LITIGANT)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseId").value((int) caseId))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.judge").value("Justice Flow"))
                .andExpect(jsonPath("$.parties", hasSize(2)))
                .andExpect(jsonPath("$.parties[?(@.name=='Ali Plaintiff')].counsel").value(contains("Adv. Lawyer One")))
                .andExpect(jsonPath("$.parties[?(@.name=='Khan Defendant')].counsel").value(contains("Adv. Lawyer Two")))
                // the PENDING hearing (h3) is hidden, the others are ordered by date
                .andExpect(jsonPath("$.hearings", hasSize(2)))
                .andExpect(jsonPath("$.hearings[*].id").value(contains((int) h1, (int) h2)))
                .andExpect(jsonPath("$.hearings[*].id").value(not(hasItem((int) h3))))
                .andExpect(jsonPath("$.hearings[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.hearings[0].outcome.outcomeType").value("NEXT_DATE_GIVEN"))
                .andExpect(jsonPath("$.hearings[0].outcome.details").value("Arguments heard, next date to follow"))
                .andExpect(jsonPath("$.hearings[1].status").value("SCHEDULED"))
                .andExpect(jsonPath("$.hearings[1].outcome").value(nullValue()))
                .andExpect(jsonPath("$.hearings[1].scheduledAt").value(matchesPattern(day2 + "T10:00(:00)?")))
                // the full history, oldest first
                .andExpect(jsonPath("$.history[*].eventType").value(contains(expectedHistory.toArray())))
                .andReturn().getResponse().getContentAsString();

        List<String> times = JsonPath.read(progress, "$.history[*].occurredAt");
        LocalDateTime previous = LocalDateTime.MIN;
        for (String t : times) {
            LocalDateTime at = LocalDateTime.parse(t);
            assertThat(at).isAfterOrEqualTo(previous);
            previous = at;
        }
        List<String> descriptions = JsonPath.read(progress, "$.history[*].description");
        assertThat(descriptions.get(1)).contains("Justice Flow");               // JUDGE_ASSIGNED
        assertThat(descriptions.get(2)).contains("Adv. Lawyer One").contains("Ali Plaintiff");
        assertThat(descriptions.get(9)).contains(h1Number).contains("NEXT_DATE_GIVEN");
        assertThat(descriptions.get(12)).contains("FILED").contains("IN_PROGRESS");
        // history is written only by successful steps: the 409/422 attempts above left no entry
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId)).hasSize(expectedHistory.size());

        // the same history through /history, and /me/cases shows the next hearing
        mvc.perform(get("/api/cases/" + caseId + "/history").header("Authorization", bearer(Role.LITIGANT)))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].eventType").value(contains(expectedHistory.toArray())));
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(Role.LITIGANT)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].caseNumber").value(matchesPattern("CASE-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[0].nextHearing").value(matchesPattern(day2 + "T10:00(:00)?")));

        // the lawyer sees the same case; the judge and the clerk also see the PENDING hearing
        mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(Role.LAWYER)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.hearings", hasSize(2)));
        for (Role internal : List.of(Role.JUDGE, Role.CLERK, Role.ADMIN)) {
            mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(internal)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.hearings", hasSize(3)))
                    .andExpect(jsonPath("$.hearings[*].id").value(hasItem((int) h3)));
        }

        // scope: an unrelated litigant, an unassigned judge and an unrelated lawyer are refused
        mvc.perform(get("/api/cases/" + caseId).header("Authorization", outsiderToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/cases/" + caseId + "/history").header("Authorization", outsiderToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", judge2Token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/me/cases").header("Authorization", outsiderToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/me/cases").header("Authorization", judge2Token))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));

        // the hearings are really owned by the assigned judge in the database
        assertThat(hearings.findById(h1).orElseThrow().getJudge().getId()).isEqualTo(judgeId);
        assertThat(hearings.findById(h3).orElseThrow().getJudge().getId()).isEqualTo(judgeId);
    }

    // ============================================================ reassignment keeps the hearings consistent

    @Test
    void reassigningTheJudgeMovesOpenHearings_andJudge2CanThenApproveThem() throws Exception { // UC-04 + UC-06
        LocalDate day = monday(280);
        long caseId = registerCase("Reassign flow");
        assignJudge(caseId, judgeId);
        long h = proposeHearing(caseId, day.atTime(10, 0));

        assignJudge(caseId, judge2Id);                                  // UC-04: judge 2 takes over the case

        mvc.perform(get("/api/hearings/pending").header("Authorization", judge2Token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].id").value(hasItem((int) h)))
                .andExpect(jsonPath("$[0].judge").value("Justice Other"));
        mvc.perform(post("/api/hearings/" + h + "/approve").header("Authorization", bearer(Role.JUDGE)))
                .andExpect(status().isForbidden());                     // the old judge lost the case
        mvc.perform(post("/api/hearings/" + h + "/approve").header("Authorization", judge2Token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
        mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(Role.ADMIN)))
                .andExpect(jsonPath("$.judge").value("Justice Other"))
                .andExpect(jsonPath("$.history[*].eventType")
                        .value(contains("REGISTRATION", "JUDGE_ASSIGNED", "HEARING_PROPOSED", "JUDGE_ASSIGNED",
                                "HEARING_SCHEDULED")));
    }

    // ================================================== wrong role / no token on every endpoint of section 4

    /** The builder is created per call (a MockHttpServletRequestBuilder is mutable: headers would pile up if reused). */
    private record Endpoint(String name, Supplier<MockHttpServletRequestBuilder> request, Set<Role> allowed) {
    }

    @Test
    void everyEndpointRefusesTheWrongRolesAndAnonymousCallers() throws Exception { // all UCs: role checks
        LocalDate day = monday(350);
        long caseId = registerCase("Role sweep");
        assignJudge(caseId, judgeId);
        long partyId = longAt(mvc.perform(get("/api/cases/" + caseId + "/progress").header("Authorization", bearer(Role.ADMIN)))
                .andReturn().getResponse().getContentAsString(), "$.parties[0].id");
        long hearingId = proposeHearing(caseId, day.atTime(9, 0));
        long listId = longAt(mvc.perform(post("/api/cause-lists").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("{\"date\":\"" + day.plusDays(7) + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(), "$.id");
        int historyBefore = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId).size();

        Set<Role> admin = EnumSet.of(Role.ADMIN);
        Set<Role> clerk = EnumSet.of(Role.CLERK);
        Set<Role> judge = EnumSet.of(Role.JUDGE);
        Set<Role> adminClerk = EnumSet.of(Role.ADMIN, Role.CLERK);
        Set<Role> clerkJudge = EnumSet.of(Role.CLERK, Role.JUDGE);
        Set<Role> everyone = EnumSet.allOf(Role.class);
        String json = MediaType.APPLICATION_JSON_VALUE;
        String c = "/api/cases/" + caseId;

        List<Endpoint> endpoints = List.of(
                // UC-12
                new Endpoint("GET users", () -> get("/api/users"), admin),
                new Endpoint("POST users", () -> post("/api/users").contentType(json).content("""
                        {"username":"sweep_user","password":"Password123!","displayName":"Sweep","role":"CLERK","employeeId":"E-SWEEP"}"""), admin),
                new Endpoint("PUT users/{id}", () -> put("/api/users/" + clerkId).contentType(json).content("{\"displayName\":\"Changed\"}"), admin),
                new Endpoint("PATCH users/{id}/role", () -> patch("/api/users/" + outsiderId + "/role").contentType(json)
                        .content("{\"role\":\"CLERK\",\"employeeId\":\"E-SWEEP2\"}"), admin),
                new Endpoint("PATCH users/{id}/deactivate", () -> patch("/api/users/" + outsiderId + "/deactivate"), admin),
                new Endpoint("GET lookup/judges", () -> get("/api/lookup/judges"), adminClerk),
                new Endpoint("GET lookup/lawyers", () -> get("/api/lookup/lawyers"), adminClerk),
                new Endpoint("GET lookup/litigants", () -> get("/api/lookup/litigants"), adminClerk),
                // UC-02, 03, 05, 10, 11
                new Endpoint("POST cases", () -> post("/api/cases").contentType(json).content("""
                        {"caseType":"CIVIL","title":"Sweep","filingDate":"%s","parties":[
                         {"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                        """.formatted(LocalDate.now(KARACHI), aliId, khanId)), clerk),
                new Endpoint("GET cases", () -> get("/api/cases"), everyone),
                new Endpoint("GET cases/{id}", () -> get(c), everyone),
                new Endpoint("GET cases/{id}/progress", () -> get(c + "/progress"), everyone),
                new Endpoint("GET cases/{id}/history", () -> get(c + "/history"), everyone),
                new Endpoint("GET me/cases", () -> get("/api/me/cases"), everyone),
                new Endpoint("GET allowed-transitions", () -> get(c + "/allowed-transitions"), clerkJudge),
                new Endpoint("PATCH status", () -> patch(c + "/status").contentType(json)
                        .content("{\"newStatus\":\"IN_PROGRESS\",\"reason\":\"sweep\"}"), clerkJudge),
                // UC-04
                new Endpoint("POST assignments/judge", () -> post(c + "/assignments/judge").contentType(json)
                        .content("{\"judgeId\":" + judge2Id + "}"), admin),
                new Endpoint("POST assignments/counsel", () -> post(c + "/assignments/counsel").contentType(json)
                        .content("{\"casePartyId\":" + partyId + ",\"lawyerId\":" + lawyer1Id + "}"), admin),
                // UC-06, D7
                new Endpoint("GET available-slots", () -> get("/api/hearings/available-slots").param("caseId", String.valueOf(caseId))
                        .param("from", day.toString()).param("to", day.toString()), clerk),
                new Endpoint("POST hearings", () -> post("/api/hearings").contentType(json)
                        .content(proposeBody(caseId, day.atTime(11, 0))), clerk),
                new Endpoint("GET hearings/pending", () -> get("/api/hearings/pending"), clerkJudge),
                new Endpoint("POST hearings/{id}/approve", () -> post("/api/hearings/" + hearingId + "/approve"), judge),
                new Endpoint("GET hearings", () -> get("/api/hearings"), clerkJudge),
                new Endpoint("GET hearings/{id}", () -> get("/api/hearings/" + hearingId), clerkJudge),
                // UC-07
                new Endpoint("PATCH reschedule", () -> patch("/api/hearings/" + hearingId + "/reschedule").contentType(json)
                        .content("{\"newDateTime\":\"" + day.atTime(12, 0) + "\",\"reason\":\"sweep\"}"), clerk),
                new Endpoint("PATCH adjourn", () -> patch("/api/hearings/" + hearingId + "/adjourn").contentType(json)
                        .content("{\"reason\":\"sweep\"}"), clerk),
                // UC-09
                new Endpoint("POST outcome", () -> post("/api/hearings/" + hearingId + "/outcome").contentType(json)
                        .content("{\"outcomeType\":\"DISPOSED\"}"), clerkJudge),
                // UC-08
                new Endpoint("POST cause-lists", () -> post("/api/cause-lists").contentType(json)
                        .content("{\"date\":\"" + day.plusDays(14) + "\"}"), clerk),
                new Endpoint("POST cause-lists/{id}/publish", () -> post("/api/cause-lists/" + listId + "/publish"), clerk),
                new Endpoint("GET cause-lists", () -> get("/api/cause-lists").param("date", day.toString()), everyone),
                // UC-01
                new Endpoint("GET auth/me", () -> get("/api/auth/me"), everyone));

        List<String> failures = new ArrayList<>();
        for (Endpoint e : endpoints) {
            // no token -> 401
            int anonymous = mvc.perform(e.request().get()).andReturn().getResponse().getStatus();
            if (anonymous != 401) {
                failures.add(e.name() + " without a token returned " + anonymous);
            }
            // a token that is not a token -> 401
            int garbage = mvc.perform(copyWithAuth(e, "Bearer not-a-jwt")).andReturn().getResponse().getStatus();
            if (garbage != 401) {
                failures.add(e.name() + " with a garbage token returned " + garbage);
            }
            // every role that is not allowed -> 403 (never 200, never 500)
            for (Role role : Role.values()) {
                if (e.allowed().contains(role)) {
                    continue;
                }
                int result = mvc.perform(copyWithAuth(e, bearer(role))).andReturn().getResponse().getStatus();
                if (result != 403) {
                    failures.add(e.name() + " as " + role + " returned " + result + " (expected 403)");
                }
            }
        }
        assertThat(failures).as("endpoints that did not refuse the wrong role / anonymous caller").isEmpty();

        // none of the refused calls changed anything
        assertThat(hearings.findById(hearingId).orElseThrow().getStatus().name()).isEqualTo("PENDING");
        assertThat(users.findById(outsiderId).orElseThrow().isActive()).isTrue();
        assertThat(users.findById(outsiderId).orElseThrow().getRole()).isEqualTo(Role.LITIGANT);
        assertThat(users.findById(clerkId).orElseThrow().getDisplayName()).isEqualTo("Clerk Flow");
        assertThat(users.existsByUsername("sweep_user")).isFalse();
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId)).hasSize(historyBefore);
    }

    @Test
    void loginRefusesTheWrongRoleAndTheWrongPassword() throws Exception { // UC-01 extensions
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"flow_clerk\",\"password\":\"" + PASSWORD + "\",\"role\":\"JUDGE\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"flow_clerk\",\"password\":\"wrong-password\",\"role\":\"CLERK\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ===================================================================================== helpers

    /** A Monday at least minDaysAhead days from today (so that every flow uses its own, far-away dates). */
    private static LocalDate monday(int minDaysAhead) {
        LocalDate d = LocalDate.now(KARACHI).plusDays(minDaysAhead);
        while (d.getDayOfWeek() != DayOfWeek.MONDAY) {
            d = d.plusDays(1);
        }
        return d;
    }

    private static String proposeBody(long caseId, LocalDateTime at) {
        return "{\"caseId\":" + caseId + ",\"scheduledAt\":\"" + at + "\"}";
    }

    private static MockHttpServletRequestBuilder copyWithAuth(Endpoint e, String authorization) {
        return e.request().get().header("Authorization", authorization);
    }

    private String bearer(Role role) {
        return token.get(role);
    }

    private static long longAt(String json, String path) {
        Object value = JsonPath.read(json, path);
        if (value instanceof List<?> list) {
            value = list.get(0);
        }
        return ((Number) value).longValue();
    }

    private String login(String username, Role role) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\",\"role\":\"" + role + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value(role.name()))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.token");
    }

    private long createUser(String username, String displayName, String role, String profileJson) throws Exception {
        String body = mvc.perform(post("/api/users").header("Authorization", bearer(Role.ADMIN))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\",\"displayName\":\""
                        + displayName + "\",\"role\":\"" + role + "\"," + profileJson + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return longAt(body, "$.id");
    }

    private long registerCase(String title) throws Exception {
        String body = mvc.perform(post("/api/cases").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"caseType":"CIVIL","title":"%s","filingDate":"%s","parties":[
                         {"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                        """.formatted(title, LocalDate.now(KARACHI), aliId, khanId)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return longAt(body, "$.id");
    }

    private void assignJudge(long caseId, long judge) throws Exception {
        mvc.perform(post("/api/cases/" + caseId + "/assignments/judge").header("Authorization", bearer(Role.ADMIN))
                .contentType(MediaType.APPLICATION_JSON).content("{\"judgeId\":" + judge + "}"))
                .andExpect(status().isNoContent());
    }

    private long proposeHearing(long caseId, LocalDateTime at) throws Exception {
        ResultActions result = mvc.perform(post("/api/hearings").header("Authorization", bearer(Role.CLERK))
                .contentType(MediaType.APPLICATION_JSON).content(proposeBody(caseId, at)))
                .andExpect(status().isCreated());
        return longAt(result.andReturn().getResponse().getContentAsString(), "$.id");
    }
}
