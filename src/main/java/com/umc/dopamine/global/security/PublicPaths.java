package com.umc.dopamine.global.security;

import java.util.List;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

/**
 * 로그인 없이 호출할 수 있는 경로 목록. 여기에 없는 경로는 모두 액세스 토큰이 필요하다.
 * 인증 인터셉터와 Swagger 보안 표시가 이 목록 하나를 함께 쓴다.
 */
public final class PublicPaths {

    private static final PathPatternParser PARSER = PathPatternParser.defaultInstance;

    // method 가 null 이면 모든 요청 방식을 허용한다.
    private static final List<Entry> ENTRIES = List.of(
            // 인증
            entry(HttpMethod.POST, "/api/auth/signup"),
            entry(HttpMethod.POST, "/api/auth/login"),
            entry(HttpMethod.POST, "/api/auth/refresh"), // 액세스 토큰 대신 refreshToken 쿠키로 인증한다
            entry(HttpMethod.GET, "/api/members/availability"),
            // 서버 상태·기본 페이지
            entry(HttpMethod.GET, "/api/health"),
            entry(HttpMethod.GET, "/"),
            // API 문서와 스프링 기본 오류 경로
            entry(null, "/swagger-ui.html"),
            entry(null, "/swagger-ui/**"),
            entry(null, "/v3/api-docs/**"),
            entry(null, "/error")
    );

    private PublicPaths() {
    }

    public static boolean isPublic(String method, String path) {
        return isPublic(method, PathContainer.parsePath(path));
    }

    public static boolean isPublic(String method, PathContainer path) {
        return ENTRIES.stream().anyMatch(entry -> entry.matches(method, path));
    }

    private static Entry entry(HttpMethod method, String pattern) {
        return new Entry(method, PARSER.parse(pattern));
    }

    private record Entry(HttpMethod method, PathPattern pattern) {

        boolean matches(String requestMethod, PathContainer path) {
            return (method == null || method.matches(requestMethod)) && pattern.matches(path);
        }
    }
}
