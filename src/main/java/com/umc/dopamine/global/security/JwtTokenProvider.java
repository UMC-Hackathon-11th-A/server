package com.umc.dopamine.global.security;

import com.umc.dopamine.global.config.AuthProperties;
import com.umc.dopamine.global.config.JwtProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

/**
 * 액세스 JWT 발급기. HS256 으로 서명하고 회원 번호(sub)와 인증 세션 식별자(sid)를 담는다.
 */
@Component
public class JwtTokenProvider {

    public static final String SESSION_ID_CLAIM = "sid";
    // HS256 은 256비트(32바이트) 이상의 키가 필요하다.
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtProperties jwtProperties;
    private final AuthProperties authProperties;
    private final Clock clock;

    public JwtTokenProvider(JwtProperties jwtProperties, AuthProperties authProperties, Clock clock) {
        this.jwtProperties = jwtProperties;
        this.authProperties = authProperties;
        this.clock = clock;
    }

    public String createAccessToken(Long memberId, String sessionId) {
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(authProperties.accessTokenValidity());
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(SESSION_ID_CLAIM, sessionId)
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey(), Jwts.SIG.HS256)
                .compact();
    }

    // 서명 키가 없으면 앱 기동은 막지 않고, 토큰을 발급하려는 시점에 오류를 낸다.
    SecretKey signingKey() {
        String secret = jwtProperties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET 이 설정되지 않았거나 32바이트보다 짧습니다.");
        }
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
