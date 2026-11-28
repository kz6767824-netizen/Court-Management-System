package com.ejudiciary.auth.dto;

import com.ejudiciary.domain.Role;

/** GET /api/auth/me: the current user and role. */
public record MeResponse(Long userId, String username, String displayName, Role role) {
}
