package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 로그인 요청.
 */
@Schema(description = "로그인 요청")
public record LoginRequest(
        @Schema(description = "아이디", example = "dopa01")
        String loginId,
        @Schema(description = "비밀번호", example = "dopa1234!")
        String password
) {
}
