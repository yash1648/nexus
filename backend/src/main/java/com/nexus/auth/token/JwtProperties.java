package com.nexus.auth.token;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

/**
 * JWT configuration. The secret MUST be supplied via NEXUS_JWT_SECRET.
 * Access tokens are short-lived; refresh tokens are long-lived and rotated.
 */
@ConfigurationProperties(prefix = "nexus.jwt")
public record JwtProperties(
        String secret,
        @DurationUnit(ChronoUnit.MINUTES) Duration accessTtlMinutes,
        @DurationUnit(ChronoUnit.DAYS) Duration refreshTtlDays
) {
    public JwtProperties {
        if (accessTtlMinutes == null) accessTtlMinutes = Duration.ofMinutes(15);
        if (refreshTtlDays == null) refreshTtlDays = Duration.ofDays(30);
    }

    public long accessTtlSeconds() {
        return accessTtlMinutes.toSeconds();
    }

    public long refreshTtlSeconds() {
        return refreshTtlDays.toSeconds();
    }
}
