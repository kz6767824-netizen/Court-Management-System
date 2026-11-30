package com.ejudiciary.causelist;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;
import com.jayway.jsonpath.JsonPath;

/** UC-08 (decision D3: one list per date) through HTTP, security and H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CauseListApiTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Karachi");

    @Autowired MockMvc mvc;
    @Autowired UserAccountRepository users;
    @Autowired JwtService jwt;
    @Autowired JudgeAssignmentRepository judgeAssignments;
    @Autowired CourtCaseRepository courtCases;

    private UserAccount clerk;
    private UserAccount judge;
    private UserAccount lawyer;
    private UserAccount ali;
    private UserAccount khan;
    private long caseA;
    private long caseB;
    private LocalDate day;

    @BeforeEach
    void setUp() throws Exception {
        clerk = user("clerk_c", Role.CLERK);
        judge = user("judge_c", Role.JUDGE);
        lawyer = user("lawyer_c", Role.LAWYER);
        ali = user("ali_c", Role.LITIGANT);
        khan = user("khan_c", Role.LITIGANT);
        caseA = registerCase();
        caseB = registerCase();
        assign(judge, caseA);
        assign(judge, caseB);
        LocalDate d = LocalDate.now(ZONE).plusDays(10);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            d = d.plusDays(1);
        }
        day = d;
    }

    @Test
    void generate_listsOnlyScheduledHearingsOfThatDateInTimeOrder() throws Exception {
        scheduled(caseB, 10, 30);
        scheduled(caseA, 10, 0);
        proposeOnly(caseA, 11, 0);                       // PENDING: must not appear
        mvc.perform(generate(clerk, day))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listNumber").value(matchesPattern("CL-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.published").value(false))
                .andExpect(jsonPath("$.entries", hasSize(2)))
                .andExpect(jsonPath("$.entries[0].sequenceNumber").value(1))
                .andExpect(jsonPath("$.entries[0].hearing.scheduledAt").value(matchesPattern(".*T10:00.*")))
                .andExpect(jsonPath("$.entries[1].sequenceNumber").value(2))
                .andExpect(jsonPath("$.entries[1].hearing.scheduledAt").value(matchesPattern(".*T10:30.*")));
    }

    @Test
    void generate_emptyDayGivesAnEmptyList() throws Exception {
        mvc.perform(generate(clerk, day.plusDays(1)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.entries", hasSize(0)));
    }

    @Test
    void generate_twiceBeforePublishingKeepsTheSameListAndRefreshesTheEntries() throws Exception {
        scheduled(caseA, 10, 0);
        String first = mvc.perform(generate(clerk, day)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.entries", hasSize(1))).andReturn().getResponse().getContentAsString();
        scheduled(caseB, 10, 30);
        String second = mvc.perform(generate(clerk, day)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.entries", hasSize(2))).andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat((Number) JsonPath.read(second, "$.id"))
                .isEqualTo(JsonPath.read(first, "$.id"));
        org.assertj.core.api.Assertions.assertThat((String) JsonPath.read(second, "$.listNumber"))
                .isEqualTo(JsonPath.read(first, "$.listNumber"));
    }

    @Test
    void publish_thenGenerateOrPublishAgainIs409() throws Exception {
        scheduled(caseA, 10, 0);
        long id = idOf(mvc.perform(generate(clerk, day)).andReturn().getResponse().getContentAsString());
        mvc.perform(post("/api/cause-lists/" + id + "/publish").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.published").value(true));
        mvc.perform(generate(clerk, day)).andExpect(status().isConflict());
        mvc.perform(post("/api/cause-lists/" + id + "/publish").header("Authorization", bearer(clerk)))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/cause-lists/999999/publish").header("Authorization", bearer(clerk)))
                .andExpect(status().isNotFound());
    }

    @Test
    void publish_rebuildsTheEntriesSoAnAdjournedHearingDropsOut() throws Exception {
        long h = scheduled(caseA, 10, 0);
        scheduled(caseB, 10, 30);
        long id = idOf(mvc.perform(generate(clerk, day)).andReturn().getResponse().getContentAsString());
        mvc.perform(patch("/api/hearings/" + h + "/adjourn").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"ill\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/cause-lists/" + id + "/publish").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.entries", hasSize(1)));
    }

    @Test
    void read_clerkSeesUnpublishedOthersSeeOnlyPublished() throws Exception {
        scheduled(caseA, 10, 0);
        long id = idOf(mvc.perform(generate(clerk, day)).andReturn().getResponse().getContentAsString());
        mvc.perform(get("/api/cause-lists").param("date", day.toString()).header("Authorization", bearer(clerk)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        for (UserAccount u : new UserAccount[] { judge, lawyer, ali }) {
            mvc.perform(get("/api/cause-lists").param("date", day.toString()).header("Authorization", bearer(u)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        }
        mvc.perform(post("/api/cause-lists/" + id + "/publish").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk());
        for (UserAccount u : new UserAccount[] { judge, lawyer, ali }) {
            mvc.perform(get("/api/cause-lists").param("date", day.toString()).header("Authorization", bearer(u)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].entries", hasSize(1)));
        }
    }

    @Test
    void accessRules() throws Exception {
        for (UserAccount u : new UserAccount[] { judge, lawyer, ali }) {
            mvc.perform(generate(u, day)).andExpect(status().isForbidden());
            mvc.perform(post("/api/cause-lists/1/publish").header("Authorization", bearer(u)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post("/api/cause-lists").contentType(MediaType.APPLICATION_JSON)
                .content("{\"date\":\"" + day + "\"}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/cause-lists").param("date", day.toString())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/cause-lists").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnprocessableEntity());
    }

    // ---------------------------------------------------------------- helpers

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder generate(UserAccount by, LocalDate d) {
        return post("/api/cause-lists").header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON).content("{\"date\":\"" + d + "\"}");
    }

    private long scheduled(long forCase, int hour, int minute) throws Exception {
        long id = proposeOnly(forCase, hour, minute);
        mvc.perform(post("/api/hearings/" + id + "/approve").header("Authorization", bearer(judge)))
                .andExpect(status().isOk());
        return id;
    }

    private long proposeOnly(long forCase, int hour, int minute) throws Exception {
        LocalDateTime at = day.atTime(hour, minute);
        String json = mvc.perform(post("/api/hearings").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"caseId\":" + forCase + ",\"scheduledAt\":\"" + at + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return idOf(json);
    }

    private static long idOf(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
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
        return idOf(json);
    }
}
