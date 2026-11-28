package com.ejudiciary.cases;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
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
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;
import com.jayway.jsonpath.JsonPath;

/** UC-02, UC-03, UC-05, UC-10, UC-11 through the real HTTP layer, security and H2 database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CasesApiTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Karachi"));

    @Autowired MockMvc mvc;
    @Autowired UserAccountRepository users;
    @Autowired JwtService jwt;
    @Autowired JudgeAssignmentRepository judgeAssignments;
    @Autowired CourtCaseRepository courtCases;
    @Autowired CaseHistoryEntryRepository historyEntries;

    private UserAccount clerk;
    private UserAccount judge;
    private UserAccount lawyer;
    private UserAccount ali;      // plaintiff
    private UserAccount khan;     // defendant
    private UserAccount outsider; // litigant with no case

    @BeforeEach
    void createUsers() {
        clerk = user("clerk_t", Role.CLERK);
        judge = user("judge_t", Role.JUDGE);
        lawyer = user("lawyer_t", Role.LAWYER);
        ali = user("ali_t", Role.LITIGANT);
        khan = user("khan_t", Role.LITIGANT);
        outsider = user("outsider_t", Role.LITIGANT);
    }

    // ------------------------------------------------------------------ UC-02

    @Test
    void clerkRegistersCase_createsNumberHistoryAndCounsel() throws Exception {
        long id = registerCase(clerk, ali, khan, lawyer);

        mvc.perform(get("/api/cases/" + id + "/progress").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseNumber").value(matchesPattern("CASE-\\d{4}-\\d{4}")))
                .andExpect(jsonPath("$.status").value("FILED"))
                .andExpect(jsonPath("$.parties", hasSize(2)))
                .andExpect(jsonPath("$.parties[?(@.name=='ali_t')].counsel").value(contains("lawyer_t")))
                .andExpect(jsonPath("$.history", hasSize(1)))
                .andExpect(jsonPath("$.history[0].eventType").value("REGISTRATION"));

        List<CaseHistoryEntry> entries = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(id);
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).getEventType()).isEqualTo(HistoryEventType.REGISTRATION);
    }

    @Test
    void register_secondCaseGetsNextNumber() throws Exception {
        long first = registerCase(clerk, ali, khan, null);
        long second = registerCase(clerk, ali, khan, null);
        String n1 = courtCases.findById(first).orElseThrow().getCaseNumber();
        String n2 = courtCases.findById(second).orElseThrow().getCaseNumber();
        assertThat(n1).isNotEqualTo(n2);
    }

    @Test
    void register_requiresPlaintiffAndDefendant() throws Exception {
        String body = """
                {"caseType":"CIVIL","title":"Only plaintiffs","filingDate":"%s",
                 "parties":[{"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"PLAINTIFF"}]}
                """.formatted(TODAY, ali.getId(), khan.getId());
        mvc.perform(post("/api/cases").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void register_rejectsUnknownLitigantAndDuplicateAndMissingTitle() throws Exception {
        String unknown = """
                {"caseType":"CIVIL","title":"X","filingDate":"%s",
                 "parties":[{"litigantId":999999,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                """.formatted(TODAY, khan.getId());
        mvc.perform(post("/api/cases").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content(unknown))
                .andExpect(status().isUnprocessableEntity());

        String duplicate = """
                {"caseType":"CIVIL","title":"X","filingDate":"%s",
                 "parties":[{"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                """.formatted(TODAY, ali.getId(), ali.getId());
        mvc.perform(post("/api/cases").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content(duplicate))
                .andExpect(status().isUnprocessableEntity());

        String noTitle = """
                {"caseType":"CIVIL","title":"","filingDate":"%s",
                 "parties":[{"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                """.formatted(TODAY, ali.getId(), khan.getId());
        mvc.perform(post("/api/cases").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content(noTitle))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void register_rejectsFutureFilingDate() throws Exception {
        String body = """
                {"caseType":"CIVIL","title":"Future","filingDate":"%s",
                 "parties":[{"litigantId":%d,"partyRole":"PLAINTIFF"},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                """.formatted(TODAY.plusDays(3), ali.getId(), khan.getId());
        mvc.perform(post("/api/cases").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void register_onlyClerkAndNeedsLogin() throws Exception {
        String body = registerBody(ali, khan, null);
        mvc.perform(post("/api/cases").header("Authorization", bearer(judge))
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/cases").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ UC-03 / scoping

    @Test
    void search_isScopedByRole() throws Exception {
        registerCase(clerk, ali, khan, lawyer);

        mvc.perform(get("/api/cases").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/cases").header("Authorization", bearer(ali)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/cases").header("Authorization", bearer(lawyer)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/cases").header("Authorization", bearer(outsider)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/cases").header("Authorization", bearer(judge)))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void search_filtersByCaseNumberStatusPartyAndType() throws Exception {
        long id = registerCase(clerk, ali, khan, null);
        String number = courtCases.findById(id).orElseThrow().getCaseNumber();

        mvc.perform(get("/api/cases").param("caseNumber", number.toLowerCase())
                .header("Authorization", bearer(clerk)))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/cases").param("caseNumber", "NOPE-0000")
                .header("Authorization", bearer(clerk)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/cases").param("status", "FILED").param("party", "KHAN")
                .param("caseType", "civil").header("Authorization", bearer(clerk)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].parties", hasSize(2)));
        mvc.perform(get("/api/cases").param("status", "DISPOSED").header("Authorization", bearer(clerk)))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/api/cases").param("from", TODAY.plusDays(1).toString())
                .header("Authorization", bearer(clerk)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void caseDetail_forbiddenOutsideScope_notFoundWhenMissing() throws Exception {
        long id = registerCase(clerk, ali, khan, null);
        mvc.perform(get("/api/cases/" + id).header("Authorization", bearer(outsider)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/cases/" + id + "/progress").header("Authorization", bearer(judge)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/cases/" + id).header("Authorization", bearer(ali)))
                .andExpect(status().isOk());
        mvc.perform(get("/api/cases/999999").header("Authorization", bearer(clerk)))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ UC-05

    @Test
    void clerkChangesStatus_validTransitionWritesHistory_invalidIs409() throws Exception {
        long id = registerCase(clerk, ali, khan, null);

        mvc.perform(get("/api/cases/" + id + "/allowed-transitions").header("Authorization", bearer(clerk)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", contains("IN_PROGRESS")));

        mvc.perform(patch("/api/cases/" + id + "/status").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newStatus\":\"IN_PROGRESS\",\"reason\":\"First hearing held\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        List<CaseHistoryEntry> entries = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(id);
        assertThat(entries).hasSize(2);
        assertThat(entries.get(1).getEventType()).isEqualTo(HistoryEventType.STATUS_UPDATE);
        assertThat(entries.get(1).getDescription()).contains("First hearing held");

        // IN_PROGRESS -> FILED is not allowed
        mvc.perform(patch("/api/cases/" + id + "/status").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newStatus\":\"FILED\",\"reason\":\"Undo\"}"))
                .andExpect(status().isConflict());
        assertThat(historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(id)).hasSize(2);
    }

    @Test
    void status_requiresReasonAndAllowedRole() throws Exception {
        long id = registerCase(clerk, ali, khan, lawyer);
        mvc.perform(patch("/api/cases/" + id + "/status").header("Authorization", bearer(clerk))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newStatus\":\"IN_PROGRESS\",\"reason\":\"\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(patch("/api/cases/" + id + "/status").header("Authorization", bearer(lawyer))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newStatus\":\"IN_PROGRESS\",\"reason\":\"x\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/cases/" + id + "/allowed-transitions").header("Authorization", bearer(ali)))
                .andExpect(status().isForbidden());
    }

    @Test
    void judgeChangesStatusOnlyOnAssignedCase() throws Exception {
        long id = registerCase(clerk, ali, khan, null);
        String body = "{\"newStatus\":\"IN_PROGRESS\",\"reason\":\"Starting trial\"}";

        mvc.perform(patch("/api/cases/" + id + "/status").header("Authorization", bearer(judge))
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        assign(judge, id);
        mvc.perform(patch("/api/cases/" + id + "/status").header("Authorization", bearer(judge))
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    // ------------------------------------------------------------------ UC-10 / UC-11

    @Test
    void myCases_forJudgeLawyerAndLitigant() throws Exception {
        long id = registerCase(clerk, ali, khan, lawyer);

        mvc.perform(get("/api/me/cases").header("Authorization", bearer(judge)))
                .andExpect(jsonPath("$", hasSize(0)));
        assign(judge, id);
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(judge)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value((int) id))
                .andExpect(jsonPath("$[0].status").value("FILED"));
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(lawyer)))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(khan)))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/me/cases").header("Authorization", bearer(outsider)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void progress_showsJudgeAfterAssignment() throws Exception {
        long id = registerCase(clerk, ali, khan, null);
        mvc.perform(get("/api/cases/" + id + "/progress").header("Authorization", bearer(ali)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.judge").doesNotExist());
        assign(judge, id);
        mvc.perform(get("/api/cases/" + id + "/progress").header("Authorization", bearer(ali)))
                .andExpect(jsonPath("$.judge").value("judge_t"))
                .andExpect(jsonPath("$.hearings", hasSize(0)));
    }

    // ---------------------------------------------------------------- helpers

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

    private void assign(UserAccount judgeUser, long caseId) {
        JudgeAssignment ja = new JudgeAssignment();
        ja.setCourtCase(courtCases.findById(caseId).orElseThrow());
        ja.setJudge(judgeUser);
        ja.setAssignedOn(TODAY);
        judgeAssignments.save(ja);
    }

    private String registerBody(UserAccount plaintiff, UserAccount defendant, UserAccount counselForPlaintiff) {
        String lawyerPart = counselForPlaintiff == null ? "" : ",\"lawyerId\":" + counselForPlaintiff.getId();
        return """
                {"caseType":"civil","title":"Ali v. Khan","description":"Property dispute","filingDate":"%s",
                 "parties":[{"litigantId":%d,"partyRole":"PLAINTIFF"%s},{"litigantId":%d,"partyRole":"DEFENDANT"}]}
                """.formatted(TODAY, plaintiff.getId(), lawyerPart, defendant.getId());
    }

    private long registerCase(UserAccount by, UserAccount plaintiff, UserAccount defendant, UserAccount counsel)
            throws Exception {
        String json = mvc.perform(post("/api/cases").header("Authorization", bearer(by))
                .contentType(MediaType.APPLICATION_JSON).content(registerBody(plaintiff, defendant, counsel)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }
}
