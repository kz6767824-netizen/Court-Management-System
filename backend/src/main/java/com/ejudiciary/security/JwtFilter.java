package com.ejudiciary.security;

import java.io.IOException;
import java.util.List;

import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.UserAccountRepository;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Reads "Authorization: Bearer <token>" and, if the token is valid, logs the user in for this request.
 * The database is checked on every request, so a deactivated account or a changed role takes effect
 * immediately: the token is accepted only if the user is still active and still has the token's role.
 * An invalid or missing token simply leaves the request unauthenticated; the security chain answers 401.
 * Created by SecurityConfig (not a bean) so it is registered once. UC-01.
 */
public class JwtFilter extends OncePerRequestFilter {

    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final UserAccountRepository users;

    public JwtFilter(JwtService jwtService, UserAccountRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)) {
            authenticate(header.substring(BEARER.length()).trim());
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        jwtService.parse(token)
                .flatMap(claims -> users.findById(claims.userId())
                        .filter(user -> user.isActive() && user.getRole() == claims.role()))
                .ifPresent(this::signIn);
    }

    private void signIn(UserAccount user) {
        CurrentUser principal = new CurrentUser(user.getId(), user.getRole(), user.getDisplayName());
        var authentication = new UsernamePasswordAuthenticationToken(principal, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
