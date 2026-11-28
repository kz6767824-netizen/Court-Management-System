package com.ejudiciary.security;

import com.ejudiciary.common.exception.UnauthorizedException;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Single entry point for "who is calling?". Other modules inject this and call get().
 * Do not read the SecurityContext directly elsewhere.
 */
@Component
public class CurrentUserProvider {

    /** @throws UnauthorizedException when nobody is logged in */
    public CurrentUser get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof CurrentUser user) {
            return user;
        }
        throw new UnauthorizedException("Authentication is required");
    }
}
