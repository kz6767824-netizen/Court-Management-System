package com.ejudiciary.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import com.ejudiciary.common.exception.ConflictException;
import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.InvalidRequestException;
import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.common.exception.UnauthorizedException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Checks the exact ApiError JSON for every status in the contract. No Spring context needed. */
class GlobalExceptionHandlerTest {

    private static final Clock FIXED =
            Clock.fixed(Instant.parse("2026-11-29T00:00:00Z"), ZoneId.of("Asia/Karachi"));

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler(FIXED))
                .build();
    }

    @Test
    void notFoundIs404() throws Exception {
        mvc.perform(get("/t/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Case 5 not found"))
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.timestamp").value("2026-11-29T05:00:00+05:00"));
    }

    @Test
    void conflictIs409() throws Exception {
        mvc.perform(get("/t/conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Judge already has a hearing at that time"));
    }

    @Test
    void forbiddenIs403() throws Exception {
        mvc.perform(get("/t/forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));
    }

    @Test
    void unauthorizedIs401() throws Exception {
        mvc.perform(get("/t/unauthorized"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void businessValidationIs422WithDetails() throws Exception {
        mvc.perform(get("/t/invalid"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.details[0]").value("parties: at least one plaintiff is required"));
    }

    @Test
    void beanValidationIs422ListingTheField() throws Exception {
        mvc.perform(post("/t/body").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.details[*]", hasItem(containsString("name:"))));
    }

    @Test
    void unreadableJsonIs400() throws Exception {
        mvc.perform(post("/t/body").contentType(MediaType.APPLICATION_JSON).content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"));
    }

    @Test
    void wrongHttpMethodIs405InTheSameShape() throws Exception {
        mvc.perform(post("/t/conflict"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"));
    }

    @Test
    void databaseConstraintViolationIs409AndLeaksNoSql() throws Exception {   // double-booking race
        mvc.perform(get("/t/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("The request conflicts with existing data"))
                .andExpect(jsonPath("$.message", not(containsString("uk_hearing"))));
    }

    @Test
    void unexpectedErrorIs500AndHidesTheInternalMessage() throws Exception {
        mvc.perform(get("/t/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Unexpected server error"))
                .andExpect(jsonPath("$.message", not(containsString("secret"))));
    }

    /** Test-only controller whose endpoints throw each exception type. */
    @RestController
    public static class ThrowingController {

        public record Body(@NotBlank String name) { }

        @GetMapping("/t/not-found")
        public String notFound() {
            throw new NotFoundException("Case 5 not found");
        }

        @GetMapping("/t/conflict")
        public String conflict() {
            throw new ConflictException("Judge already has a hearing at that time");
        }

        @GetMapping("/t/forbidden")
        public String forbidden() {
            throw new ForbiddenException("Not your case");
        }

        @GetMapping("/t/unauthorized")
        public String unauthorized() {
            throw new UnauthorizedException("Invalid credentials");
        }

        @GetMapping("/t/invalid")
        public String invalid() {
            throw new InvalidRequestException("Validation failed", List.of("parties: at least one plaintiff is required"));
        }

        @PostMapping("/t/body")
        public String body(@Valid @RequestBody Body body) {
            return body.name();
        }

        @GetMapping("/t/duplicate")
        public String duplicate() {
            throw new DataIntegrityViolationException("could not execute statement; constraint uk_hearing_judge_time");
        }

        @GetMapping("/t/boom")
        public String boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}
