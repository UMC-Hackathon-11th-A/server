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
     */
    public record RefreshCookie(
            String name,
            String path,
            Boolean secure,
            String sameSite
    ) {

        // 재발급 API 의 @CookieValue 이름으로도 쓴다. 이름을 바꾸면 그쪽도 함께 바꿔야 한다.
        public static final String DEFAULT_NAME = "refreshToken";

        public RefreshCookie {
            name = name != null ? name : DEFAULT_NAME;
            path = path != null ? path : "/api/auth/refresh";
            secure = secure != null ? secure : Boolean.TRUE;
            sameSite = sameSite != null ? sameSite : "Lax";
        }
    }
}
