package com.ejudiciary.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.common.NumberGenerator;

/**
 * Checks the dev seed (db/dev/V30__seed_demo_data.sql) on H2: structure, business rules and that every demo
 * account can really log in with Password123!. It uses its OWN in-memory database and loads the dev seed
 * location, so the other tests (which run on an empty database) are not affected.
 */
@SpringBootTest(properties = {
        "spring.flyway.locations=classpath:db/migration,classpath:db/dev",
        "spring.datasource.url=jdbc:h2:mem:ejudiciary_seed_test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeedDataTest {

    private static final String DEMO_PASSWORD = "Password123!";

    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder encoder;
    @Autowired MockMvc mvc;
    @Autowired NumberGenerator numbers;

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    private Set<String> strings(String sql) {
        return jdbc.queryForList(sql, String.class).stream().collect(Collectors.toSet());
    }

    @Test
    void hasTheAgreedNumberOfUsersPerRole() {
        Map<String, Integer> perRole = new HashMap<>();
        jdbc.query("select role, count(*) as c from user_account group by role",
                rs -> { perRole.put(rs.getString("role"), rs.getInt("c")); });
        assertThat(perRole).containsEntry("ADMIN", 1).containsEntry("CLERK", 2).containsEntry("JUDGE", 3)
                .containsEntry("LAWYER", 4).containsEntry("LITIGANT", 8).hasSize(5);
    }

    @Test
    void everyPasswordIsABcryptHashOfThePasswordInTheDocs() {
        List<String> hashes = jdbc.queryForList("select password_hash from user_account", String.class);
        assertThat(hashes).hasSize(18);
        for (String hash : hashes) {
            assertThat(hash).startsWith("$2");
            assertThat(encoder.matches(DEMO_PASSWORD, hash)).isTrue();
            assertThat(encoder.matches("wrong-password", hash)).isFalse();
        }
    }

    @Test
    void everyUserHasItsRoleProfileRow() {
        Map<String, String> tableByRole = Map.of("ADMIN", "admin_profile", "CLERK", "clerk_profile",
                "JUDGE", "judge_profile", "LAWYER", "lawyer_profile", "LITIGANT", "litigant_profile");
        tableByRole.forEach((role, table) -> {
            int users = count("select count(*) from user_account where role = ?", role);
            int joined = count("select count(*) from user_account u join " + table
                    + " p on p.user_id = u.id where u.role = ?", role);
            assertThat(joined).as("profile rows for " + role).isEqualTo(users);
        });
    }

    @Test
    void casesCoverTheWholeLifecycleAndEveryCaseIsComplete() {
        assertThat(count("select count(*) from court_case")).isEqualTo(6);
        assertThat(strings("select distinct current_status from court_case"))
                .containsExactlyInAnyOrder("FILED", "IN_PROGRESS", "JUDGMENT_RESERVED", "DISPOSED");
        assertThat(count("select count(*) from court_case c where not exists (select 1 from case_party p "
                + "where p.case_id = c.id and p.party_role = 'PLAINTIFF') or not exists (select 1 from case_party p "
                + "where p.case_id = c.id and p.party_role = 'DEFENDANT')")).isZero();
        assertThat(count("select count(*) from court_case c where not exists (select 1 from case_history_entry e "
                + "where e.case_id = c.id and e.event_type = 'REGISTRATION')")).isZero();
    }

    @Test
    void onlyTheFreshCaseHasNoJudgeYet() {
        List<String> withoutJudge = jdbc.queryForList("select c.case_number from court_case c where not exists "
                + "(select 1 from judge_assignment j where j.case_id = c.id and j.ended_on is null)", String.class);
        assertThat(withoutJudge).containsExactly("CASE-2026-0001");
    }

    @Test
    void hearingsCoverEveryStatusAndFollowTheOutcomeRule() {
        assertThat(strings("select distinct status from hearing"))
                .containsExactlyInAnyOrder("PENDING", "SCHEDULED", "ADJOURNED", "COMPLETED");
        assertThat(count("select count(*) from hearing h where h.status = 'COMPLETED' and not exists "
                + "(select 1 from hearing_outcome o where o.hearing_id = h.id)")).isZero();
        assertThat(count("select count(*) from hearing h join hearing_outcome o on o.hearing_id = h.id "
                + "where h.status <> 'COMPLETED'")).isZero();
        assertThat(count("select count(*) from hearing where status = 'ADJOURNED' and scheduled_at is not null")).isZero();
    }

    @Test
    void everyDatedHearingIsAValidSlot() {
        List<Timestamp> times = jdbc.queryForList(
                "select scheduled_at from hearing where scheduled_at is not null", Timestamp.class);
        assertThat(times).isNotEmpty();
        for (Timestamp t : times) {
            LocalDateTime when = t.toLocalDateTime();
            assertThat(when.getDayOfWeek()).isNotIn(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY);
            assertThat(when.getMinute()).isIn(0, 30);
            assertThat(when.toLocalTime()).isBetween(LocalTime.of(9, 0), LocalTime.of(15, 30));
        }
    }

    @Test
    void currentCaseStatusMatchesTheLastHistoryEntry() {
        assertThat(count("select count(*) from court_case c where c.current_status <> "
                + "(select e.resulting_status from case_history_entry e where e.case_id = c.id "
                + "order by e.occurred_at desc, e.id desc limit 1)")).isZero();
    }

    @Test
    void numberSequencesContinueAfterTheSeededNumbers() {
        assertThat(count("select last_number from number_sequence where seq_prefix = 'CASE' and seq_year = 2026"))
                .isEqualTo(count("select count(*) from court_case"));
        assertThat(count("select last_number from number_sequence where seq_prefix = 'HRG' and seq_year = 2026"))
                .isEqualTo(count("select count(*) from hearing"));
        assertThat(count("select last_number from number_sequence where seq_prefix = 'CL' and seq_year = 2026"))
                .isEqualTo(count("select count(*) from cause_list"));
    }

    @Test
    @Transactional
    void newlyGeneratedNumbersNeverCollideWithSeededOnes() {
        String caseNumber = numbers.next("CASE");
        String hearingNumber = numbers.next("HRG");
        String listNumber = numbers.next("CL");
        assertThat(count("select count(*) from court_case where case_number = ?", caseNumber)).isZero();
        assertThat(count("select count(*) from hearing where hearing_number = ?", hearingNumber)).isZero();
        assertThat(count("select count(*) from cause_list where list_number = ?", listNumber)).isZero();
    }

    @Test
    void everyDemoAccountCanLogInWithItsOwnRole() throws Exception {
        List<Map<String, Object>> users = jdbc.queryForList("select username, role from user_account");
        assertThat(users).hasSize(18);
        for (Map<String, Object> u : users) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"username\":\"%s\",\"password\":\"%s\",\"role\":\"%s\"}"
                            .formatted(u.get("username"), DEMO_PASSWORD, u.get("role"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.token", not(emptyOrNullString())))
                    .andExpect(jsonPath("$.role").value(u.get("role")));
        }
    }

    @Test
    void loginWithTheWrongRoleOrPasswordIsRejected() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"lit.ali\",\"password\":\"" + DEMO_PASSWORD + "\",\"role\":\"JUDGE\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"admin\",\"password\":\"nope\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isUnauthorized());
    }
}
