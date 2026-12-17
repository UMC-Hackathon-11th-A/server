package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 토큰 재발급 응답 본문. 새 리프레시 토큰은 본문이 아니라 쿠키로만 내려준다.
 */
@Schema(description = "토큰 재발급 응답 (새 리프레시 토큰은 Set-Cookie 로 전달)")
public record RefreshResponse(
        @Schema(description = "새 액세스 JWT. 15분 유효", example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,
        @Schema(description = "토큰 종류", example = "Bearer")
        String tokenType
) {

    private static final String BEARER = "Bearer";

    public static RefreshResponse bearer(String accessToken) {
        return new RefreshResponse(accessToken, BEARER);
    }
}
