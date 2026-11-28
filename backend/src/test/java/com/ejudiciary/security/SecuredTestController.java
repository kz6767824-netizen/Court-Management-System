package com.ejudiciary.security;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * TEST-ONLY endpoints (lives in src/test, never shipped). They let AuthApiTest prove that role checks
 * answer 403 in the ApiError shape and that CurrentUserProvider works inside a real request.
 */
@RestController
@RequestMapping("/api/test")
public class SecuredTestController {

    private final CurrentUserProvider currentUserProvider;

    public SecuredTestController(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    @PreAuthorize("hasRole('CLERK')")
    @GetMapping("/clerk-only")
    public String clerkOnly() {
        return "ok";
    }

    @GetMapping("/who-am-i")
    public CurrentUser whoAmI() {
        return currentUserProvider.get();
    }
}
