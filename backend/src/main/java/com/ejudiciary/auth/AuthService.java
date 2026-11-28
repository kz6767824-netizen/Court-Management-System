package com.ejudiciary.auth;

import java.util.Optional;

import com.ejudiciary.auth.dto.LoginRequest;
import com.ejudiciary.auth.dto.LoginResponse;
import com.ejudiciary.auth.dto.MeResponse;
import com.ejudiciary.common.exception.UnauthorizedException;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.CurrentUser;
import com.ejudiciary.security.JwtService;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-01 Authenticate User. */
@Service
public class AuthService {

    /** One message for every failure so a caller cannot tell which part was wrong (UC-01 special requirements). */
    static final String INVALID_LOGIN = "Invalid username, password or role";

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    /** Checked when the username does not exist, so unknown users cost the same time as wrong passwords. */
    private final String timingEqualiserHash;

    public AuthService(UserAccountRepository users, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.timingEqualiserHash = passwordEncoder.encode("timing-equaliser");
    }

    /**
     * UC-01: 8a wrong credentials, 8b role does not match the account, and a deactivated account
     * all end in the same 401.
     */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<UserAccount> found = users.findByUsername(request.username());
        String hash = found.map(UserAccount::getPasswordHash).orElse(timingEqualiserHash);
        boolean passwordMatches = passwordEncoder.matches(request.password(), hash);

        UserAccount user = found
                .filter(u -> passwordMatches && u.isActive() && u.getRole() == request.role())
                .orElseThrow(() -> new UnauthorizedException(INVALID_LOGIN));

        String token = jwtService.generateToken(user.getId(), user.getRole());
        return new LoginResponse(token, user.getId(), user.getDisplayName(), user.getRole());
    }

    /** GET /api/auth/me. */
    @Transactional(readOnly = true)
    public MeResponse me(CurrentUser current) {
        UserAccount user = users.findById(current.userId())
                .orElseThrow(() -> new UnauthorizedException("Authentication is required"));
        return new MeResponse(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole());
    }
}
