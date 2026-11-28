package com.ejudiciary.auth;

import com.ejudiciary.auth.dto.LoginRequest;
import com.ejudiciary.auth.dto.LoginResponse;
import com.ejudiciary.auth.dto.MeResponse;
import com.ejudiciary.security.CurrentUserProvider;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** UC-01 Authenticate User: HTTP only, all rules live in AuthService. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CurrentUserProvider currentUserProvider;

    public AuthController(AuthService authService, CurrentUserProvider currentUserProvider) {
        this.authService = authService;
        this.currentUserProvider = currentUserProvider;
    }

    /** Public. 401 for bad credentials, role mismatch or inactive account; 422 for missing fields. */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Any logged-in role. */
    @GetMapping("/me")
    public MeResponse me() {
        return authService.me(currentUserProvider.get());
    }
}
