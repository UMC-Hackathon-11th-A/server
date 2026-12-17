package com.umc.dopamine.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PublicPathsTest {

    @ParameterizedTest
    @CsvSource({
            "POST, /api/auth/signup",
            "POST, /api/auth/login",
            "POST, /api/auth/refresh",
            "GET, /api/members/availability",
            "GET, /api/health",
            "GET, /swagger-ui/index.html",
            "GET, /v3/api-docs",
            "GET, /v3/api-docs/swagger-config"
    })
    void publicPaths(String method, String path) {
        assertThat(PublicPaths.isPublic(method, path)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "POST, /api/auth/logout",
            "GET, /api/auth/login",          // 공개는 요청 방식까지 일치해야 한다
            "DELETE, /api/members/availability",
            "GET, /api/trials",
            "POST, /api/auth/signup/extra"
    })
    void protectedPaths(String method, String path) {
        assertThat(PublicPaths.isPublic(method, path)).isFalse();
    }

    @Test
    void anyMethodIsAllowedForApiDocs() {
        assertThat(PublicPaths.isPublic("HEAD", "/v3/api-docs")).isTrue();
    }
}
