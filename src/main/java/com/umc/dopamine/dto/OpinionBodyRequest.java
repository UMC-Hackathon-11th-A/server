package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "의견 작성·수정 요청")
public record OpinionBodyRequest(
        @Schema(description = "의견 본문. 앞뒤 공백 제거 후 1~300자", example = "저라면 헤어집니다")
        String body
) {
}
