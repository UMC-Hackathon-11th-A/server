package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 회원가입 응답. 생성된 회원 번호를 돌려준다.
 */
@Schema(description = "회원가입 응답")
public record SignupResponse(
        @Schema(description = "생성된 회원 번호", example = "1")
        Long memberId
) {
}
