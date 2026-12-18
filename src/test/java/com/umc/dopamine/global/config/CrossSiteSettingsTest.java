package com.umc.dopamine.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.umc.dopamine.global.security.RefreshTokenCookieFactory;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseCookie;

/**
 * 크로스 사이트 운영 설정값(CORS Origin, 리프레시 쿠키 SameSite) 검증 단위 테스트.
 */
class CrossSiteSettingsTest {

    @Test
    void sameSiteDefaultsToLaxAndAcceptsAnyCase() {
        assertThat(cookie(null, true).sameSite()).isEqualTo("Lax");
        assertThat(cookie("", true).sameSite()).isEqualTo("Lax");
        assertThat(cookie("lax", true).sameSite()).isEqualTo("Lax");
        assertThat(cookie("STRICT", true).sameSite()).isEqualTo("Strict");
        assertThat(cookie(" none ", true).sameSite()).isEqualTo("None");
    }

    @Test
    void sameSiteNoneRequiresSecure() {
        assertThatThrownBy(() -> cookie("None", false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("REFRESH_COOKIE_SECURE");
        // secure 를 비워 두면 기본값 true 라서 None 과 함께 쓸 수 있다.
        assertThat(cookie("None", null).secure()).isTrue();
    }

    @Test
    void unknownSameSiteIsRejected() {
        assertThatThrownBy(() -> cookie("Relaxed", true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("REFRESH_COOKIE_SAME_SITE");
    }

    @Test
    void everyRefreshCookieUsesTheConfiguredSameSite() {
        for (String sameSite : new String[]{"Lax", "Strict", "None"}) {
            RefreshTokenCookieFactory factory = new RefreshTokenCookieFactory(
                    new AuthProperties(null, null, 0, null, cookie(sameSite, true)));

            // 로그인·재발급·로그아웃/탈퇴(삭제) 모두 같은 속성으로 내려가야 브라우저가 같은 쿠키로 본다.
            for (ResponseCookie issued : new ResponseCookie[]{
                    factory.issue("token"), factory.issue("token", Duration.ofMinutes(1)), factory.expire()}) {
                assertThat(issued.toString())
                        .contains("SameSite=" + sameSite)
                        .contains("Secure")
                        .contains("HttpOnly")
                        .contains("Path=/api/auth/refresh");
            }
        }
    }

    @Test
    void emptyCorsOriginsDisableCors() {
        assertThat(new CorsProperties(null).enabled()).isFalse();
        assertThat(new CorsProperties("").enabled()).isFalse();
        assertThat(new CorsProperties(" , ").enabled()).isFalse();
    }

    @Test
    void corsOriginsAreSplitByCommaAndTrimmed() {
        CorsProperties properties = new CorsProperties(" https://a.example.app ,https://b.example.app,");

        assertThat(properties.enabled()).isTrue();
        assertThat(properties.origins()).containsExactly("https://a.example.app", "https://b.example.app");
    }

    @Test
    void wildcardOrTrailingSlashOriginIsRejected() {
        assertThatThrownBy(() -> new CorsProperties("*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'*'");
        assertThatThrownBy(() -> new CorsProperties("https://*.vercel.app"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CorsProperties("https://a.example.app/"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'/'");
    }

    private AuthProperties.RefreshCookie cookie(String sameSite, Boolean secure) {
        return new AuthProperties.RefreshCookie(null, null, secure, sameSite);
    }
}
