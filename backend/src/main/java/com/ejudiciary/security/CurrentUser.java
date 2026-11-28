package com.ejudiciary.security;

import com.ejudiciary.domain.Role;

/** The logged-in user as seen by every module. Obtain it from CurrentUserProvider.get(). */
public record CurrentUser(Long userId, Role role, String displayName) {
}
