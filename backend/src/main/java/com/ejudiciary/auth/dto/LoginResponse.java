package com.ejudiciary.auth.dto;

import com.ejudiciary.domain.Role;

/** Successful login (ARCHITECTURE.md section 4). */
public record LoginResponse(String token, Long userId, String displayName, Role role) {
}
