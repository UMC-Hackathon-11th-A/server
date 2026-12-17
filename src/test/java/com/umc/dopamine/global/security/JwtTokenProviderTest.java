package com.umc.dopamine.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.config.JwtProperties;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.support.MutableClock;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Date;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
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
    void parseReturnsMemberIdAndSessionId() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET), authProperties, clock);
        String token = provider.createAccessToken(7L, "session-1");

        AccessTokenClaims claims = provider.parseAccessToken(token);

        assertThat(claims.memberId()).isEqualTo(7L);
        assertThat(claims.sessionId()).isEqualTo("session-1");
    }

    @Test
    void parseRejectsExpiredToken() {
        MutableClock mutableClock = new MutableClock(NOW, ZoneId.of("Asia/Seoul"));
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET), authProperties, mutableClock);
        String token = provider.createAccessToken(7L, "session-1");

        mutableClock.advance(Duration.ofMinutes(14));
        assertThat(provider.parseAccessToken(token).memberId()).isEqualTo(7L);

        mutableClock.advance(Duration.ofMinutes(1));
        assertUnauthorized(() -> provider.parseAccessToken(token));
    }

    @Test
    void parseRejectsTokenSignedWithAnotherKey() {
        JwtTokenProvider forger = new JwtTokenProvider(
                new JwtProperties("another-secret-key-for-forged-tokens-32b!"), authProperties, clock);
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET), authProperties, clock);

        assertUnauthorized(() -> provider.parseAccessToken(forger.createAccessToken(7L, "session-1")));
    }

    @Test
    void parseRejectsMalformedTokenAndMissingClaims() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET), authProperties, clock);
        Date expiresAt = Date.from(NOW.plusSeconds(60));
        String noSessionId = Jwts.builder().subject("7").expiration(expiresAt)
                .signWith(provider.signingKey()).compact();
        String nonNumericSubject = Jwts.builder().subject("abc").claim(JwtTokenProvider.SESSION_ID_CLAIM, "s")
                .expiration(expiresAt).signWith(provider.signingKey()).compact();

        assertUnauthorized(() -> provider.parseAccessToken("not-a-jwt"));
        assertUnauthorized(() -> provider.parseAccessToken(noSessionId));
        assertUnauthorized(() -> provider.parseAccessToken(nonNumericSubject));
    }

    @Test
    void missingOrShortSecretFailsOnlyWhenIssuing() {
        JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties("short"), authProperties, clock);

        assertThatThrownBy(() -> provider.createAccessToken(1L, "session"))
                .isInstanceOf(IllegalStateException.class);
    }

    private void assertUnauthorized(ThrowingCallable call) {
        assertThatThrownBy(call)
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.UNAUTHORIZED));
    }
}
