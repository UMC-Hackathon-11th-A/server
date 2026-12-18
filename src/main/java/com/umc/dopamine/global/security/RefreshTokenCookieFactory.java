package com.umc.dopamine.global.security;

import com.umc.dopamine.global.config.AuthProperties;
import java.time.Duration;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰 쿠키를 만든다. 로그인·재발급·로그아웃·탈퇴가 같은 이름·경로·속성을 쓰도록 한곳에 모았다.
 * 속성은 application.yaml 의 auth.refresh-cookie.* 로 바꿀 수 있다.
 */
@Component
public class RefreshTokenCookieFactory {

    private final AuthProperties authProperties;

    public RefreshTokenCookieFactory(AuthProperties authProperties) {
        this.authProperties = authProperties;
    }

    // 로그인: 세션 유효기간(7일) 동안 유지
    public ResponseCookie issue(String refreshToken) {
        return create(refreshToken, authProperties.refreshSessionValidity());
    }

    // 재발급: 세션 만료까지 남은 시간만큼만 유지
    public ResponseCookie issue(String refreshToken, Duration maxAge) {
        return create(refreshToken, maxAge);
    }

    // 로그아웃·탈퇴: 브라우저가 쿠키를 지우도록 빈 값과 Max-Age=0 을 보낸다.
    public ResponseCookie expire() {
        return create("", Duration.ZERO);
    }

    private ResponseCookie create(String value, Duration maxAge) {
        AuthProperties.RefreshCookie cookie = authProperties.refreshCookie();
        return ResponseCookie.from(cookie.name(), value)
                .httpOnly(true)
                .secure(cookie.secure())
                .sameSite(cookie.sameSite())
                .path(cookie.path())
                .maxAge(maxAge)
                .build();
    }
}
