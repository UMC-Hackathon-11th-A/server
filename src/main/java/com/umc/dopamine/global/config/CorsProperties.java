package com.umc.dopamine.global.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * CORS 설정값(application.yaml 의 cors.*).
 * 운영 프론트(Vercel)가 다른 도메인의 API 를 직접 호출할 때만 쓴다. 로컬은 Vite 프록시로 같은 출처라 비워 둔다.
 *
 * @param allowedOrigins 허용할 Origin 목록. 쉼표로 구분한 문자열(CORS_ALLOWED_ORIGINS)로 받는다.
 *                       비어 있으면 CORS 를 등록하지 않는다. 쿠키를 함께 보내므로 '*' 는 쓸 수 없다.
 */
@ConfigurationProperties(prefix = "cors")
public record CorsProperties(String allowedOrigins) {

    public CorsProperties {
        for (String origin : split(allowedOrigins)) {
            if (origin.contains("*")) {
                throw new IllegalArgumentException(
                        "CORS_ALLOWED_ORIGINS 에 '*' 는 쓸 수 없습니다. 자격 증명(쿠키)을 허용하므로 Origin 을 정확히 적어 주세요.");
            }
            if (origin.endsWith("/")) {
                throw new IllegalArgumentException(
                        "CORS_ALLOWED_ORIGINS 의 Origin 끝에 '/' 를 붙이지 마세요: " + origin);
            }
        }
    }

    public List<String> origins() {
        return split(allowedOrigins);
    }

    public boolean enabled() {
        return !origins().isEmpty();
    }

    private static List<String> split(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList();
    }
}
