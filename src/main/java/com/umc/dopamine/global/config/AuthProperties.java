package com.umc.dopamine.global.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 인증 관련 설정값(application.yaml 의 auth.*).
 * 설정이 없으면 API 명세서의 확정값을 기본값으로 쓴다.
 */
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(
        Duration accessTokenValidity,
        Duration refreshSessionValidity,
        int maxLoginFailures,
        Duration loginLockDuration,
        RefreshCookie refreshCookie
) {

    public AuthProperties {
        accessTokenValidity = accessTokenValidity != null ? accessTokenValidity : Duration.ofMinutes(15);
        refreshSessionValidity = refreshSessionValidity != null ? refreshSessionValidity : Duration.ofDays(7);
        maxLoginFailures = maxLoginFailures > 0 ? maxLoginFailures : 5;
        loginLockDuration = loginLockDuration != null ? loginLockDuration : Duration.ofMinutes(1);
        refreshCookie = refreshCookie != null ? refreshCookie : new RefreshCookie(null, null, null, null);
    }

    /**
     * 리프레시 토큰 쿠키 속성. 로컬 http 에서 확인할 때는 secure 를 false 로 바꿀 수 있다.
     * sameSite 는 Lax·Strict·None 만 받고, None 이면 secure 가 true 여야 한다.
     */
    public record RefreshCookie(
            String name,
            String path,
            Boolean secure,
            String sameSite
    ) {

        // 재발급 API 의 @CookieValue 이름으로도 쓴다. 이름을 바꾸면 그쪽도 함께 바꿔야 한다.
        public static final String DEFAULT_NAME = "refreshToken";
        private static final String NONE = "None";

        public RefreshCookie {
            name = name != null ? name : DEFAULT_NAME;
            path = path != null ? path : "/api/auth/refresh";
            secure = secure != null ? secure : Boolean.TRUE;
            sameSite = normalizeSameSite(sameSite);
            // SameSite=None 은 Secure 가 없으면 브라우저가 쿠키를 버리므로 시작 단계에서 막는다.
            if (NONE.equals(sameSite) && !secure) {
                throw new IllegalArgumentException(
                        "REFRESH_COOKIE_SAME_SITE=None 이면 REFRESH_COOKIE_SECURE 는 true 여야 합니다.");
            }
        }

        // 크로스 사이트(Vercel → API 도메인) 운영에서는 None, 같은 사이트·로컬에서는 Lax 를 쓴다.
        private static String normalizeSameSite(String value) {
            if (value == null || value.isBlank()) {
                return "Lax";
            }
            return switch (value.trim().toLowerCase(java.util.Locale.ROOT)) {
                case "lax" -> "Lax";
                case "strict" -> "Strict";
                case "none" -> NONE;
                default -> throw new IllegalArgumentException(
                        "REFRESH_COOKIE_SAME_SITE 는 Lax, Strict, None 중 하나여야 합니다: " + value);
            };
        }
    }
}
