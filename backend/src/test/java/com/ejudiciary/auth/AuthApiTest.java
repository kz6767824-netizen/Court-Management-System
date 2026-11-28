package com.ejudiciary.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import com.ejudiciary.config.JwtProperties;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.JwtService;
import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** UC-01 end to end through the real security chain (MockMvc), plus the shared 401/403 behaviour. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthApiTest {

    private static final String PASSWORD = "Password123!";
    private static final String GENERIC = "Invalid username, password or role";

    @Autowired MockMvc mvc;
    @Autowired UserAccountRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired JwtService jwtService;
    @Autowired JwtProperties jwtProperties;

    private UserAccount clerk;
    private UserAccount judge;
    private UserAccount inactive;

    @BeforeEach
    void seedUsers() {
        clerk = user("clerk1", Role.CLERK, true);
        judge = user("judge1", Role.JUDGE, true);
        inactive = user("retired1", Role.CLERK, false);
    }

    // ---- login ---------------------------------------------------------------------------

    @Test
    void validLoginReturnsTokenAndProfile() throws Exception {
        mvc.perform(loginRequest("clerk1", PASSWORD, "CLERK"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.userId").value(clerk.getId()))
                .andExpect(jsonPath("$.displayName").value("Display clerk1"))
                .andExpect(jsonPath("$.role").value("CLERK"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void tokenFromLoginCarriesTheRoleAndUserId() throws Exception {
        String token = loginToken("judge1", "JUDGE");

        assertThat(jwtService.parse(token)).get()
                .satisfies(claims -> {
                    assertThat(claims.role()).isEqualTo(Role.JUDGE);
                    assertThat(claims.userId()).isEqualTo(judge.getId());
                });
    }

    @Test
    void wrongPasswordIs401() throws Exception {                                  // extension 8a
        mvc.perform(loginRequest("clerk1", "wrong-password", "CLERK"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(GENERIC));
    }

    @Test
    void wrongRoleForTheAccountIs401() throws Exception {                         // extension 8b
        mvc.perform(loginRequest("clerk1", PASSWORD, "JUDGE"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GENERIC));
    }

    @Test
    void inactiveAccountIs401WithTheSameMessage() throws Exception {
        mvc.perform(loginRequest("retired1", PASSWORD, "CLERK"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GENERIC));
    }

    @Test
    void unknownUserIs401WithTheSameMessage() throws Exception {
        mvc.perform(loginRequest("nobody", PASSWORD, "CLERK"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(GENERIC));
    }

    @Test
    void missingFieldsAre422() throws Exception {                                  // extension 6a
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("username:"))))
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("password:"))))
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("role:"))));
    }

    @Test
    void unknownRoleValueIs400() throws Exception {
        mvc.perform(loginRequest("clerk1", PASSWORD, "KING"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // ---- /me and token checks ------------------------------------------------------------

    @Test
    void meReturnsTheCurrentUserAndRole() throws Exception {
        String token = loginToken("clerk1", "CLERK");

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(clerk.getId()))
                .andExpect(jsonPath("$.username").value("clerk1"))
                .andExpect(jsonPath("$.displayName").value("Display clerk1"))
                .andExpect(jsonPath("$.role").value("CLERK"));
    }

    @Test
    void missingTokenIs401InTheApiErrorShape() throws Exception {
        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value("Authentication is required"))
                .andExpect(jsonPath("$.timestamp", not(emptyString())))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    @Test
    void invalidTokenIs401() throws Exception {
        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void expiredTokenIs401() throws Exception {
        Clock twoDaysAgo = Clock.fixed(Instant.now().minus(Duration.ofDays(2)), ZoneId.of("Asia/Karachi"));
        String expired = new JwtService(jwtProperties, twoDaysAgo).generateToken(clerk.getId(), Role.CLERK);

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenStopsWorkingWhenTheAccountIsDeactivated() throws Exception {
        String token = loginToken("clerk1", "CLERK");
        clerk.setActive(false);
        users.saveAndFlush(clerk);

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenStopsWorkingWhenTheRoleChangedAfterIssue() throws Exception {
        String token = loginToken("clerk1", "CLERK");
        clerk.setRole(Role.LAWYER);
        users.saveAndFlush(clerk);

        mvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void everythingExceptLoginNeedsAToken() throws Exception {
        mvc.perform(get("/api/cases")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/anything-else")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownEndpointWithATokenIs404InTheApiErrorShape() throws Exception {
        String token = loginToken("clerk1", "CLERK");

        mvc.perform(get("/api/does-not-exist").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    // ---- roles (403) and CurrentUserProvider ---------------------------------------------

    @Test
    void wrongRoleGets403InTheApiErrorShape() throws Exception {
        String judgeToken = loginToken("judge1", "JUDGE");

        mvc.perform(get("/api/test/clerk-only").header(HttpHeaders.AUTHORIZATION, "Bearer " + judgeToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void rightRoleIsAllowed() throws Exception {
        String clerkToken = loginToken("clerk1", "CLERK");

        mvc.perform(get("/api/test/clerk-only").header(HttpHeaders.AUTHORIZATION, "Bearer " + clerkToken))
                .andExpect(status().isOk());
    }

    @Test
    void currentUserProviderSeesTheCallerInsideARequest() throws Exception {
        String token = loginToken("judge1", "JUDGE");

        mvc.perform(get("/api/test/who-am-i").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(judge.getId()))
                .andExpect(jsonPath("$.role").value("JUDGE"))
                .andExpect(jsonPath("$.displayName").value("Display judge1"));
    }

    // ---- CORS ----------------------------------------------------------------------------

    @Test
    void corsPreflightIsAllowedForTheFrontendOrigin() throws Exception {
        mvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type,authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
    }

    @Test
    void corsPreflightIsRejectedForOtherOrigins() throws Exception {
        mvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    // ---- helpers -------------------------------------------------------------------------

    private UserAccount user(String username, Role role, boolean active) {
        UserAccount u = new UserAccount();
        u.setUsername(username);
        u.setPasswordHash(encoder.encode(PASSWORD));
        u.setDisplayName("Display " + username);
        u.setRole(role);
        u.setActive(active);
        return users.saveAndFlush(u);
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder loginRequest(
            String username, String password, String role) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"role\":\"" + role + "\"}");
    }

    private String loginToken(String username, String role) throws Exception {
        String body = mvc.perform(loginRequest(username, PASSWORD, role))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }
}
