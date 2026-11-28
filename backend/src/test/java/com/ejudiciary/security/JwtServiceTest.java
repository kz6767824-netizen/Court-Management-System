package com.ejudiciary.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Base64;
import java.util.Date;

import com.ejudiciary.config.JwtProperties;
import com.ejudiciary.domain.Role;
import com.ejudiciary.security.JwtService.TokenClaims;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import org.junit.jupiter.api.Test;

/** UC-01: token creation and checking, with a fixed Clock so expiry is exact. */
class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-12345";
    private static final ZoneId KARACHI = ZoneId.of("Asia/Karachi");
    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    private static JwtService service(String secret, Instant now) {
        return new JwtService(new JwtProperties(secret, 480), Clock.fixed(now, KARACHI));
    }

    @Test
    void tokenRoundTripsUserIdAndRole() {
        JwtService jwt = service(SECRET, NOW);
        String token = jwt.generateToken(7L, Role.JUDGE);

        assertThat(jwt.parse(token)).contains(new TokenClaims(7L, Role.JUDGE));
    }

    @Test
    void tokenPayloadCarriesTheRole() {
        String token = service(SECRET, NOW).generateToken(7L, Role.LAWYER);
        String payload = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);

        assertThat(payload).contains("\"role\":\"LAWYER\"").contains("\"sub\":\"7\"");
    }

    @Test
    void tokenIsAcceptedUntilItExpiresAndRejectedAfter() {
        String token = service(SECRET, NOW).generateToken(7L, Role.CLERK);

        assertThat(service(SECRET, NOW.plus(Duration.ofMinutes(479))).parse(token)).isPresent();
        assertThat(service(SECRET, NOW.plus(Duration.ofMinutes(481))).parse(token)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String foreign = service("another-secret-another-secret-another-1", NOW).generateToken(7L, Role.ADMIN);

        assertThat(service(SECRET, NOW).parse(foreign)).isEmpty();
    }

    @Test
    void tamperedPayloadIsRejected() {
        String[] parts = service(SECRET, NOW).generateToken(7L, Role.LITIGANT).split("\\.");
        String forgedPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"7\",\"role\":\"ADMIN\"}".getBytes(StandardCharsets.UTF_8));

        assertThat(service(SECRET, NOW).parse(parts[0] + "." + forgedPayload + "." + parts[2])).isEmpty();
    }

    @Test
    void unsignedTokenIsRejected() {
        String unsigned = Jwts.builder().subject("7").claim("role", "ADMIN").compact();

        assertThat(service(SECRET, NOW).parse(unsigned)).isEmpty();
    }

    @Test
    void tokenWithAnUnknownRoleIsRejected() {
        String token = Jwts.builder()
                .subject("7").claim("role", "KING")
                .expiration(Date.from(NOW.plus(Duration.ofHours(1))))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThat(service(SECRET, NOW).parse(token)).isEmpty();
    }

    @Test
    void garbageEmptyAndNullAreRejected() {
        JwtService jwt = service(SECRET, NOW);

        assertThat(jwt.parse("not-a-token")).isEmpty();
        assertThat(jwt.parse("")).isEmpty();
        assertThat(jwt.parse(null)).isEmpty();
    }

    @Test
    void missingOrShortSecretStopsTheApplicationFromStarting() {
        assertThatThrownBy(() -> service(null, NOW)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> service("short", NOW)).isInstanceOf(IllegalStateException.class);
    }
}
