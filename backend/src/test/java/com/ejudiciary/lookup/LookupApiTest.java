package com.ejudiciary.lookup;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.domain.JudgeProfile;
import com.ejudiciary.domain.LawyerProfile;
import com.ejudiciary.domain.LitigantProfile;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.JudgeProfileRepository;
import com.ejudiciary.domain.repository.LawyerProfileRepository;
import com.ejudiciary.domain.repository.LitigantProfileRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;

/** GET /api/lookup/{judges|lawyers|litigants}: UC-02 / UC-04 / UC-12 dropdowns. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LookupApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired UserAccountRepository users;
    @Autowired JudgeProfileRepository judgeProfiles;
    @Autowired LawyerProfileRepository lawyerProfiles;
    @Autowired LitigantProfileRepository litigantProfiles;

    private UserAccount admin;
    private UserAccount clerk;
    private UserAccount judge;
    private UserAccount inactiveJudge;
    private UserAccount lawyer;
    private UserAccount litigant;
    private UserAccount noProfileJudge;

    @BeforeEach
    void setUp() {
        admin = user("lk_admin", Role.ADMIN, true);
        clerk = user("lk_clerk", Role.CLERK, true);
        judge = user("lk_judge", Role.JUDGE, true);
        inactiveJudge = user("lk_judge_off", Role.JUDGE, false);
        noProfileJudge = user("lk_judge_bare", Role.JUDGE, true);
        lawyer = user("lk_lawyer", Role.LAWYER, true);
        litigant = user("lk_litigant", Role.LITIGANT, true);

        JudgeProfile jp = new JudgeProfile();
        jp.setUserId(judge.getId());
        jp.setJudgeNumber("J-LK-1");
        judgeProfiles.save(jp);
        JudgeProfile jp2 = new JudgeProfile();
        jp2.setUserId(inactiveJudge.getId());
        jp2.setJudgeNumber("J-LK-2");
        judgeProfiles.save(jp2);
        LawyerProfile lp = new LawyerProfile();
        lp.setUserId(lawyer.getId());
        lp.setBarNumber("BAR-LK-1");
        lawyerProfiles.save(lp);
        LitigantProfile tp = new LitigantProfile();
        tp.setUserId(litigant.getId());
        tp.setLitigantNumber("LIT-LK-1");
        tp.setNationalId("LK-NID-1");
        litigantProfiles.save(tp);
    }

    @Test
    void adminAndClerkGetActiveUsersWithNumbers() throws Exception { // UC-04 / UC-02 dropdowns
        for (UserAccount caller : new UserAccount[] { admin, clerk }) {
            mvc.perform(get("/api/lookup/judges").header("Authorization", bearer(caller)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.name=='lk_judge')].number").value(hasItem("J-LK-1")))
                    .andExpect(jsonPath("$[?(@.name=='lk_judge')].id").value(hasItem(judge.getId().intValue())))
                    .andExpect(jsonPath("$[*].name").value(not(hasItem("lk_judge_off"))))
                    .andExpect(jsonPath("$[*].name").value(not(hasItem("lk_lawyer"))));
            mvc.perform(get("/api/lookup/lawyers").header("Authorization", bearer(caller)))
                    .andExpect(jsonPath("$[?(@.name=='lk_lawyer')].number").value(hasItem("BAR-LK-1")));
            mvc.perform(get("/api/lookup/litigants").header("Authorization", bearer(caller)))
                    .andExpect(jsonPath("$[?(@.name=='lk_litigant')].number").value(hasItem("LIT-LK-1")));
        }
    }

    @Test
    void userWithoutProfileFallsBackToUsername() throws Exception {
        mvc.perform(get("/api/lookup/judges").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$[?(@.name=='lk_judge_bare')].number").value(hasItem("lk_judge_bare")));
    }

    @Test
    void otherRolesAreForbiddenAndAnonymousIsUnauthorized() throws Exception {
        for (UserAccount caller : new UserAccount[] { judge, lawyer, litigant }) {
            for (String kind : new String[] { "judges", "lawyers", "litigants" }) {
                mvc.perform(get("/api/lookup/" + kind).header("Authorization", bearer(caller)))
                        .andExpect(status().isForbidden());
            }
        }
        mvc.perform(get("/api/lookup/judges")).andExpect(status().isUnauthorized());
    }

    private UserAccount user(String username, Role role, boolean active) {
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash("not-used-in-these-tests");
        u.setDisplayName(username);
        u.setRole(role);
        u.setActive(active);
        return users.save(u);
    }

    private String bearer(UserAccount u) {
        return "Bearer " + jwt.generateToken(u.getId(), u.getRole());
    }
}
