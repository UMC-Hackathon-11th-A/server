package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "대표 칭호 선택 요청")
public record FeaturedTitleRequest(
        @Schema(description = "대표로 선택할 획득 칭호의 ID. 칭호 목록 API에서 확인", example = "3", requiredMode = Schema.RequiredMode.REQUIRED)
        Long titleId) {
}
