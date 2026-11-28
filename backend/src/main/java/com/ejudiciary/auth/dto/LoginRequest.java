package com.ejudiciary.auth.dto;

import com.ejudiciary.domain.Role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /api/auth/login body (UC-01). Missing fields give 422 (extension 6a). 72 = BCrypt's input limit. */
public record LoginRequest(
        @NotBlank String username,
        @NotBlank @Size(max = 72) String password,
        @NotNull Role role) {
}
