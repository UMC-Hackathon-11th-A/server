package com.umc.dopamine.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-for-unit-tests-only-32bytes!";
    private static final Instant NOW = Instant.now();

    private final AuthProperties authProperties = new AuthProperties(null, null, 0, null, null);
    private final Clock clock = Clock.fixed(NOW, ZoneId.of("Asia/Seoul"));

    @Test
    void accessTokenContainsMemberIdSessionIdAndFifteenMinuteExpiry() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET), authProperties, clock);

        String token = provider.createAccessToken(7L, "11111111-2222-3333-4444-555555555555");

        Claims claims = Jwts.parser()
                .verifyWith(provider.signingKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.get(JwtTokenProvider.SESSION_ID_CLAIM, String.class))
                .isEqualTo("11111111-2222-3333-4444-555555555555");
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime())
                .isEqualTo(15 * 60 * 1000L);
    }

    @Test
    void missingOrShortSecretFailsOnlyWhenIssuing() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties("short"), authProperties, clock);

        assertThatThrownBy(() -> provider.createAccessToken(1L, "session"))
                .isInstanceOf(IllegalStateException.class);
    }
}
