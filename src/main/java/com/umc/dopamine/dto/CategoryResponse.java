package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "카테고리 목록 항목")
public record CategoryResponse(
        @Schema(description = "카테고리 번호", example = "2")
        Long categoryId,

        @Schema(description = "카테고리 이름", example = "연애")
        String name,

        @Schema(description = "카테고리 한 줄 설명", example = "썸 · 연애 · 결혼 갈등")
        String description,

        @Schema(description = "해당 카테고리의 재판 수(재판이 없으면 0)", example = "528")
        long activeTrialCount
) {
}
