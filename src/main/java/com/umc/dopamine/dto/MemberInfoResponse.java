package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record MemberInfoResponse(
        @Schema(description = "회원 번호", example = "1") Long memberId,
        @Schema(description = "로그인 아이디", example = "dopa01") String loginId,
        @Schema(description = "닉네임", example = "도파민러") String nickname,
        @Schema(description = "대표 칭호. 없으면 null", nullable = true) FeaturedTitle featuredTitle) {
    public record FeaturedTitle(
            @Schema(description = "대표 칭호 ID", example = "3") Long titleId,
            @Schema(description = "대표 칭호 이름", example = "첫 재판") String name) {
    }
}
