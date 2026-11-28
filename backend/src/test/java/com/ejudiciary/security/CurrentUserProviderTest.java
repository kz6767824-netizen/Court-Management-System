package com.ejudiciary.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import com.ejudiciary.common.exception.UnauthorizedException;
import com.ejudiciary.domain.Role;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

class CurrentUserProviderTest {

    private final CurrentUserProvider provider = new CurrentUserProvider();

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void returnsTheLoggedInUser() {
        CurrentUser user = new CurrentUser(5L, Role.CLERK, "Clerk One");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                user, null, List.of(new SimpleGrantedAuthority("ROLE_CLERK"))));

        assertThat(provider.get()).isEqualTo(user);
    }

    @Test
    void throwsWhenNobodyIsLoggedIn() {
        SecurityContextHolder.clearContext();

        assertThatThrownBy(provider::get).isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void throwsForAnAnonymousCaller() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThatThrownBy(provider::get).isInstanceOf(UnauthorizedException.class);
    }
}
