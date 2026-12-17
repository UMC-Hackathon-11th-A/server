package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 로그인 응답 본문. 리프레시 토큰은 본문이 아니라 쿠키로만 내려준다.
 */
@Schema(description = "로그인 응답 (리프레시 토큰은 Set-Cookie 로 전달)")
public record LoginResponse(
        @Schema(description = "액세스 JWT. 15분 유효, Authorization: Bearer 헤더에 넣어 쓴다", example = "eyJhbGciOiJIUzI1NiJ9...")
        String accessToken,
        @Schema(description = "토큰 종류", example = "Bearer")
        String tokenType,
        @Schema(description = "회원 번호", example = "1")
        Long memberId,
        @Schema(description = "닉네임", example = "도파민러")
        String nickname
) {

    private static final String BEARER = "Bearer";

    public static LoginResponse bearer(String accessToken, Long memberId, String nickname) {
        return new LoginResponse(accessToken, BEARER, memberId, nickname);
    }
}
