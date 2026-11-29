package com.ejudiciary.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.domain.CaseParty;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.ClerkProfile;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.JudgeProfile;
import com.ejudiciary.domain.LegalRepresentation;
import com.ejudiciary.domain.PartyRole;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.AdminProfileRepository;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.ClerkProfileRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.JudgeProfileRepository;
import com.ejudiciary.domain.repository.LawyerProfileRepository;
import com.ejudiciary.domain.repository.LegalRepresentationRepository;
import com.ejudiciary.domain.repository.LitigantProfileRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;

/** UC-12 Manage Users and Roles through the real HTTP layer, security and H2. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserApiTest {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Karachi"));

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired PasswordEncoder encoder;
    @Autowired UserAccountRepository users;
    @Autowired AdminProfileRepository adminProfiles;
    @Autowired ClerkProfileRepository clerkProfiles;
    @Autowired JudgeProfileRepository judgeProfiles;
    @Autowired LawyerProfileRepository lawyerProfiles;
    @Autowired LitigantProfileRepository litigantProfiles;
    @Autowired CourtCaseRepository courtCases;
    @Autowired CasePartyRepository parties;
    @Autowired JudgeAssignmentRepository judgeAssignments;
    @Autowired LegalRepresentationRepository representations;

    private UserAccount admin;
    private UserAccount clerk;
    private UserAccount judge;
    private UserAccount lawyer;
    private UserAccount litigant;

    @BeforeEach
    void setUp() {
        admin = user("u12_admin", Role.ADMIN);
        clerk = user("u12_clerk", Role.CLERK);
        judge = user("u12_judge", Role.JUDGE);
        lawyer = user("u12_lawyer", Role.LAWYER);
        litigant = user("u12_litigant", Role.LITIGANT);
    }

    // ------------------------------------------------------------------ create

    @Test
    void createsEachRoleWithItsProfile() throws Exception { // UC-12 main
        create("u12_new_admin", "ADMIN", "\"adminId\":\"A-U12-1\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ADMIN")).andExpect(jsonPath("$.active").value(true));
        create("u12_new_clerk", "CLERK", "\"employeeId\":\"E-U12-1\"").andExpect(status().isCreated());
        create("u12_new_judge", "JUDGE",
                "\"judgeNumber\":\"J-U12-1\",\"designation\":\"District Judge\",\"courtroomNo\":\"3\"")
                .andExpect(status().isCreated());
        create("u12_new_lawyer", "LAWYER", "\"barNumber\":\"B-U12-1\",\"chamberAddress\":\"Blue Area\"")
                .andExpect(status().isCreated());
        create("u12_new_litigant", "LITIGANT",
                "\"litigantNumber\":\"L-U12-1\",\"nationalId\":\"NID-U12-1\",\"address\":\"Rawalpindi\"")
                .andExpect(status().isCreated());

        assertThat(adminProfiles.existsByAdminId("A-U12-1")).isTrue();
        assertThat(clerkProfiles.existsByEmployeeId("E-U12-1")).isTrue();
        JudgeProfile jp = judgeProfiles.findById(id("u12_new_judge")).orElseThrow();
        assertThat(jp.getJudgeNumber()).isEqualTo("J-U12-1");
        assertThat(jp.getDesignation()).isEqualTo("District Judge");
        assertThat(jp.getCourtroomNo()).isEqualTo("3");
        assertThat(lawyerProfiles.findById(id("u12_new_lawyer")).orElseThrow().getChamberAddress()).isEqualTo("Blue Area");
        assertThat(litigantProfiles.findById(id("u12_new_litigant")).orElseThrow().getNationalId()).isEqualTo("NID-U12-1");
    }

    @Test
    void createdPasswordIsBcryptedNeverReturned_andTheAccountCanLogIn() throws Exception {
        String body = create("u12_login", "CLERK", "\"employeeId\":\"E-U12-LOGIN\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("$2");
        UserAccount stored = users.findByUsername("u12_login").orElseThrow();
        assertThat(stored.getPasswordHash()).startsWith("$2");
        assertThat(encoder.matches("Password123!", stored.getPasswordHash())).isTrue();

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"u12_login\",\"password\":\"Password123!\",\"role\":\"CLERK\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CLERK"));
    }

    @Test
    void duplicateUsernameAndDuplicateProfileNumbersAre409() throws Exception { // UC-12 extension
        create("u12_dup", "JUDGE", "\"judgeNumber\":\"J-U12-D\"").andExpect(status().isCreated());
        create("u12_dup", "JUDGE", "\"judgeNumber\":\"J-U12-D2\"").andExpect(status().isConflict());
        create("u12_dup2", "JUDGE", "\"judgeNumber\":\"J-U12-D\"").andExpect(status().isConflict());

        create("u12_dup_l1", "LITIGANT", "\"litigantNumber\":\"L-U12-D\",\"nationalId\":\"NID-D\"")
                .andExpect(status().isCreated());
        create("u12_dup_l2", "LITIGANT", "\"litigantNumber\":\"L-U12-D\",\"nationalId\":\"NID-D2\"")
                .andExpect(status().isConflict());
        create("u12_dup_l3", "LITIGANT", "\"litigantNumber\":\"L-U12-D3\",\"nationalId\":\"NID-D\"")
                .andExpect(status().isConflict());
        assertThat(users.existsByUsername("u12_dup2")).isFalse();
        assertThat(users.existsByUsername("u12_dup_l2")).isFalse();
    }

    @Test
    void createValidation_is422_andCreatesNothing() throws Exception { // UC-12 extension
        create("u12_bad1", "JUDGE", "").andExpect(status().isUnprocessableEntity());                       // no judgeNumber
        create("u12_bad2", "LITIGANT", "\"litigantNumber\":\"L-X\"").andExpect(status().isUnprocessableEntity()); // no nationalId
        create("u12_bad3", "WIZARD", "").andExpect(status().isUnprocessableEntity());                       // unknown role
        create("u12_bad4", "ADMIN", "").andExpect(status().isUnprocessableEntity());                        // no adminId
        create("u12_bad5", "CLERK", "\"employeeId\":\"  \"").andExpect(status().isUnprocessableEntity());   // blank
        raw("{\"username\":\"u12_bad6\",\"password\":\"short\",\"displayName\":\"X\",\"role\":\"CLERK\",\"employeeId\":\"E1\"}")
                .andExpect(status().isUnprocessableEntity()).andExpect(jsonPath("$.details[0]").exists());
        raw("{\"password\":\"Password123!\",\"displayName\":\"X\",\"role\":\"CLERK\",\"employeeId\":\"E1\"}")
                .andExpect(status().isUnprocessableEntity());
        raw("{\"username\":\"u12_bad7\",\"password\":\"Password123!\",\"displayName\":\"  \",\"role\":\"CLERK\",\"employeeId\":\"E1\"}")
                .andExpect(status().isUnprocessableEntity());
        raw("{\"username\":\"a b\",\"password\":\"Password123!\",\"displayName\":\"X\",\"role\":\"CLERK\",\"employeeId\":\"E1\"}")
                .andExpect(status().isUnprocessableEntity());
        for (String name : List.of("u12_bad1", "u12_bad2", "u12_bad3", "u12_bad4", "u12_bad5", "u12_bad6", "u12_bad7")) {
            assertThat(users.existsByUsername(name)).as(name).isFalse();
        }
    }

    // ------------------------------------------------------------------ access control

    @Test
    void nonAdminsAreForbidden_andAnonymousIsUnauthorized() throws Exception {
        for (UserAccount who : List.of(clerk, judge, lawyer, litigant)) {
            String h = bearer(who);
            mvc.perform(get("/api/users").header("Authorization", h)).andExpect(status().isForbidden());
            mvc.perform(post("/api/users")
                    .header("Authorization", h).contentType(MediaType.APPLICATION_JSON)
                    .content(createJson("u12_x", "CLERK", "\"employeeId\":\"E-X\"")))
                    .andExpect(status().isForbidden());
            mvc.perform(put("/api/users/" + clerk.getId()).header("Authorization", h)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"displayName\":\"Z\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/users/" + clerk.getId() + "/role").header("Authorization", h)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"ADMIN\",\"adminId\":\"A-X\"}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch("/api/users/" + clerk.getId() + "/deactivate").header("Authorization", h))
                    .andExpect(status().isForbidden());
        }
        assertThat(users.findById(clerk.getId()).orElseThrow().isActive()).isTrue();
        assertThat(users.findById(clerk.getId()).orElseThrow().getRole()).isEqualTo(Role.CLERK);

        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/users/" + clerk.getId() + "/deactivate")).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ list

    @Test
    void listsAllUsersOrByRole_withoutPasswordHash() throws Exception {
        mvc.perform(get("/api/users").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].username").value(hasItem("u12_judge")))
                .andExpect(jsonPath("$[*].username").value(hasItem("u12_clerk")))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/users").param("role", "JUDGE").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$[*].username").value(hasItem("u12_judge")))
                .andExpect(jsonPath("$[*].username").value(not(hasItem("u12_clerk"))))
                .andExpect(jsonPath("$[?(@.username=='u12_judge')].displayName").value(hasItem("Display u12_judge")));
        mvc.perform(get("/api/users").param("role", "NOPE").header("Authorization", bearer(admin)))
                .andExpect(status().isUnprocessableEntity());
    }

    // ------------------------------------------------------------------ update

    @Test
    void updateChangesOnlyTheSentFields() throws Exception {
        saveJudgeProfile(judge, "J-U12-U", "Senior Judge", "5");
        String hash = users.findById(judge.getId()).orElseThrow().getPasswordHash();

        mvc.perform(put("/api/users/" + judge.getId()).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"displayName\":\"Justice Updated\",\"contactNo\":\"0300-1\",\"designation\":\"Chief Judge\","
                        + "\"role\":\"ADMIN\",\"username\":\"hacker\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayName").value("Justice Updated"))
                .andExpect(jsonPath("$.contactNo").value("0300-1"))
                .andExpect(jsonPath("$.username").value("u12_judge"))   // username cannot change
                .andExpect(jsonPath("$.role").value("JUDGE"));          // role cannot change here

        UserAccount after = users.findById(judge.getId()).orElseThrow();
        assertThat(after.getPasswordHash()).isEqualTo(hash);            // password untouched
        JudgeProfile p = judgeProfiles.findById(judge.getId()).orElseThrow();
        assertThat(p.getDesignation()).isEqualTo("Chief Judge");
        assertThat(p.getCourtroomNo()).isEqualTo("5");                  // not sent, not changed
        assertThat(p.getJudgeNumber()).isEqualTo("J-U12-U");
    }

    @Test
    void updateCanResetPassword_blankPasswordIsIgnored() throws Exception {
        UserAccount target = user("u12_pw", Role.CLERK);
        saveClerkProfile(target, "E-U12-PW");
        String before = users.findById(target.getId()).orElseThrow().getPasswordHash();

        update(target, "{\"password\":\"   \",\"displayName\":\"Same\"}").andExpect(status().isOk());
        assertThat(users.findById(target.getId()).orElseThrow().getPasswordHash()).isEqualTo(before);

        update(target, "{\"password\":\"short\"}").andExpect(status().isUnprocessableEntity());
        assertThat(users.findById(target.getId()).orElseThrow().getPasswordHash()).isEqualTo(before);

        update(target, "{\"password\":\"BrandNew#2026\"}").andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"u12_pw\",\"password\":\"BrandNew#2026\",\"role\":\"CLERK\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void updateValidationAndConflicts() throws Exception {
        saveJudgeProfile(judge, "J-U12-V1", null, null);
        UserAccount other = user("u12_judge2", Role.JUDGE);
        saveJudgeProfile(other, "J-U12-V2", null, null);

        update(judge, "{\"displayName\":\"  \"}").andExpect(status().isUnprocessableEntity());
        update(judge, "{\"judgeNumber\":\" \"}").andExpect(status().isUnprocessableEntity());
        update(judge, "{\"judgeNumber\":\"J-U12-V2\"}").andExpect(status().isConflict());   // taken by another judge
        update(judge, "{\"judgeNumber\":\"J-U12-V1\"}").andExpect(status().isOk());         // own number is fine
        update(judge, "{\"displayName\":\"" + "x".repeat(101) + "\"}").andExpect(status().isUnprocessableEntity());
        mvc.perform(put("/api/users/999999").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"displayName\":\"Z\"}"))
                .andExpect(status().isNotFound());
        assertThat(judgeProfiles.findById(judge.getId()).orElseThrow().getJudgeNumber()).isEqualTo("J-U12-V1");
    }

    // ------------------------------------------------------------------ change role

    @Test
    void changeRole_keepsOldProfile_createsNewOne_andReusesItOnTheWayBack() throws Exception { // D9
        UserAccount target = user("u12_mover", Role.CLERK);
        saveClerkProfile(target, "E-U12-M");

        role(target, "{\"role\":\"JUDGE\",\"judgeNumber\":\"J-U12-M\",\"designation\":\"Judge\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("JUDGE"));
        assertThat(users.findById(target.getId()).orElseThrow().getRole()).isEqualTo(Role.JUDGE);
        assertThat(judgeProfiles.existsByJudgeNumber("J-U12-M")).isTrue();
        assertThat(clerkProfiles.existsById(target.getId())).isTrue();   // old profile kept

        role(target, "{\"role\":\"CLERK\"}").andExpect(status().isOk())  // profile exists: no fields needed
                .andExpect(jsonPath("$.role").value("CLERK"));
        assertThat(judgeProfiles.existsById(target.getId())).isTrue();   // still kept
        assertThat(clerkProfiles.findById(target.getId()).orElseThrow().getEmployeeId()).isEqualTo("E-U12-M");
    }

    @Test
    void changeRole_missingProfileFieldsIs422_unknownRole422_unknownUser404() throws Exception {
        UserAccount target = user("u12_mover2", Role.CLERK);
        saveClerkProfile(target, "E-U12-M2");
        role(target, "{\"role\":\"JUDGE\"}").andExpect(status().isUnprocessableEntity());
        role(target, "{\"role\":\"LITIGANT\",\"litigantNumber\":\"L-M2\"}").andExpect(status().isUnprocessableEntity());
        role(target, "{\"role\":\"WIZARD\"}").andExpect(status().isUnprocessableEntity());
        role(target, "{}").andExpect(status().isUnprocessableEntity());
        assertThat(users.findById(target.getId()).orElseThrow().getRole()).isEqualTo(Role.CLERK);
        assertThat(judgeProfiles.existsById(target.getId())).isFalse();

        mvc.perform(patch("/api/users/999999/role").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content("{\"role\":\"CLERK\",\"employeeId\":\"E\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void changeRole_duplicateNewProfileNumberIs409() throws Exception {
        saveJudgeProfile(judge, "J-U12-TAKEN", null, null);
        UserAccount target = user("u12_mover3", Role.CLERK);
        saveClerkProfile(target, "E-U12-M3");
        role(target, "{\"role\":\"JUDGE\",\"judgeNumber\":\"J-U12-TAKEN\"}").andExpect(status().isConflict());
        assertThat(users.findById(target.getId()).orElseThrow().getRole()).isEqualTo(Role.CLERK);
    }

    @Test
    void changeRole_409_ownRole_sameRole() throws Exception {
        patchRole(admin, "{\"role\":\"CLERK\",\"employeeId\":\"E-SELF\"}").andExpect(status().isConflict());
        assertThat(users.findById(admin.getId()).orElseThrow().getRole()).isEqualTo(Role.ADMIN);
        UserAccount c = user("u12_same", Role.CLERK);
        role(c, "{\"role\":\"CLERK\",\"employeeId\":\"E-SAME\"}").andExpect(status().isConflict());
    }

    @Test
    void changeRole_409_judgeWithCurrentAssignment() throws Exception {
        CourtCase c = newCase();
        assign(c, judge);
        role(judge, "{\"role\":\"CLERK\",\"employeeId\":\"E-J\"}").andExpect(status().isConflict());
        assertThat(users.findById(judge.getId()).orElseThrow().getRole()).isEqualTo(Role.JUDGE);

        // once the assignment has ended the judge may change role
        JudgeAssignment current = judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(c.getId()).orElseThrow();
        current.setEndedOn(TODAY);
        judgeAssignments.saveAndFlush(current);
        role(judge, "{\"role\":\"CLERK\",\"employeeId\":\"E-J\"}").andExpect(status().isOk());
    }

    @Test
    void changeRole_409_lawyerWithCurrentCounsel() throws Exception {
        CourtCase c = newCase();
        CaseParty party = party(c, litigant, PartyRole.PLAINTIFF);
        LegalRepresentation r = new LegalRepresentation();
        r.setCaseParty(party);
        r.setLawyer(lawyer);
        r.setStartsOn(TODAY);
        representations.saveAndFlush(r);
        role(lawyer, "{\"role\":\"CLERK\",\"employeeId\":\"E-L\"}").andExpect(status().isConflict());

        r.setEndsOn(TODAY);
        representations.saveAndFlush(r);
        role(lawyer, "{\"role\":\"CLERK\",\"employeeId\":\"E-L\"}").andExpect(status().isOk());
    }

    @Test
    void changeRole_409_litigantWhoIsAParty() throws Exception {
        party(newCase(), litigant, PartyRole.DEFENDANT);
        role(litigant, "{\"role\":\"CLERK\",\"employeeId\":\"E-LIT\"}").andExpect(status().isConflict());
        assertThat(users.findById(litigant.getId()).orElseThrow().getRole()).isEqualTo(Role.LITIGANT);
    }

    @Test
    void changeRole_oldTokenStopsWorking() throws Exception {
        UserAccount target = user("u12_tok", Role.CLERK);
        saveClerkProfile(target, "E-U12-TOK");
        String oldToken = bearer(target);
        mvc.perform(get("/api/auth/me").header("Authorization", oldToken)).andExpect(status().isOk());
        role(target, "{\"role\":\"ADMIN\",\"adminId\":\"A-U12-TOK\"}").andExpect(status().isOk());
        mvc.perform(get("/api/auth/me").header("Authorization", oldToken)).andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------------ deactivate

    @Test
    void deactivate_blocksLoginAndTheExistingToken() throws Exception {
        UserAccount target = user("u12_off", Role.LAWYER);
        String token = bearer(target);
        mvc.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isOk());

        mvc.perform(patch("/api/users/" + target.getId() + "/deactivate").header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        assertThat(users.findById(target.getId()).orElseThrow().isActive()).isFalse();
        mvc.perform(get("/api/auth/me").header("Authorization", token)).andExpect(status().isUnauthorized());

        // idempotent
        mvc.perform(patch("/api/users/" + target.getId() + "/deactivate").header("Authorization", bearer(admin)))
                .andExpect(status().isOk());
    }

    @Test
    void deactivate_ownAccountIs409_unknownUserIs404() throws Exception {
        mvc.perform(patch("/api/users/" + admin.getId() + "/deactivate").header("Authorization", bearer(admin)))
                .andExpect(status().isConflict());
        assertThat(users.findById(admin.getId()).orElseThrow().isActive()).isTrue();
        mvc.perform(patch("/api/users/999999/deactivate").header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ helpers

    private ResultActions create(String username, String role, String profileJson) throws Exception {
        return raw(createJson(username, role, profileJson));
    }

    private ResultActions raw(String json) throws Exception {
        return mvc.perform(post("/api/users")
                .header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String createJson(String username, String role, String profileJson) {
        return "{\"username\":\"" + username + "\",\"password\":\"Password123!\",\"displayName\":\"Display "
                + username + "\",\"contactNo\":\"0300-0000000\",\"role\":\"" + role + "\""
                + (profileJson.isEmpty() ? "" : "," + profileJson) + "}";
    }

    private ResultActions update(UserAccount target, String json) throws Exception {
        return mvc.perform(put("/api/users/" + target.getId()).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions role(UserAccount target, String json) throws Exception {
        return patchRole(target, json);
    }

    private ResultActions patchRole(UserAccount target, String json) throws Exception {
        return mvc.perform(patch("/api/users/" + target.getId() + "/role").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private Long id(String username) {
        return users.findByUsername(username).orElseThrow().getId();
    }

    private void saveJudgeProfile(UserAccount u, String number, String designation, String courtroom) {
        JudgeProfile p = new JudgeProfile();
        p.setUserId(u.getId());
        p.setJudgeNumber(number);
        p.setDesignation(designation);
        p.setCourtroomNo(courtroom);
        judgeProfiles.saveAndFlush(p);
    }

    private void saveClerkProfile(UserAccount u, String employeeId) {
        ClerkProfile p = new ClerkProfile();
        p.setUserId(u.getId());
        p.setEmployeeId(employeeId);
        clerkProfiles.saveAndFlush(p);
    }

    private CourtCase newCase() {
        CourtCase c = new CourtCase();
        c.setCaseNumber("U12-" + (System.nanoTime() % 100_000_000L));
        c.setCaseType("CIVIL");
        c.setTitle("User test case");
        c.setFilingDate(TODAY);
        c.setCurrentStatus(CaseStatus.FILED);
        c.setRegisteredBy(clerk);
        return courtCases.saveAndFlush(c);
    }

    private CaseParty party(CourtCase c, UserAccount who, PartyRole role) {
        CaseParty p = new CaseParty();
        p.setCourtCase(c);
        p.setLitigant(who);
        p.setPartyRole(role);
        p.setJoinedOn(TODAY);
        return parties.saveAndFlush(p);
    }

    private void assign(CourtCase c, UserAccount j) {
        JudgeAssignment a = new JudgeAssignment();
        a.setCourtCase(c);
        a.setJudge(j);
        a.setAssignedOn(TODAY);
        judgeAssignments.saveAndFlush(a);
    }

    private UserAccount user(String username, Role role) {
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode("Password123!"));
        u.setDisplayName("Display " + username);
        u.setRole(role);
        u.setActive(true);
        return users.save(u);
    }

    private String bearer(UserAccount u) {
        return "Bearer " + jwt.generateToken(u.getId(), u.getRole());
    }
}
