package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record FeaturedTitleResponse(
        @Schema(description = "대표 칭호 ID", example = "3") Long titleId,
        @Schema(description = "대표 칭호 이름", example = "첫 재판") String name) {
}
