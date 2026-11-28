package com.ejudiciary.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * JWT settings (UC-01). The secret comes from configuration only:
 * dev/test profiles carry a clearly labelled throw-away key, prod must supply JWT_SECRET.
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, @DefaultValue("480") long expirationMinutes) {
}
