package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 회원가입 요청. 형식 검증은 메시지·오류 코드 순서를 명세대로 맞추기 위해 서비스에서 한다.
 */
@Schema(description = "회원가입 요청")
public record SignupRequest(
        @Schema(description = "아이디. 영문 소문자와 숫자 4~8자", example = "dopa01")
        String loginId,
        @Schema(description = "비밀번호. 영문과 숫자를 포함한 8~20자 (특수문자 가능, 공백·한글 불가). 아이디와 달라야 한다", example = "dopa1234!")
        String password,
        @Schema(description = "비밀번호 확인. password 와 같아야 한다", example = "dopa1234!")
        String passwordConfirm,
        @Schema(description = "닉네임. 한글·영문·숫자 2~10자", example = "도파민러")
        String nickname
) {
}
