package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "의견 수정 응답")
public record OpinionUpdateResponse(
        @Schema(description = "의견 번호", example = "12")
        Long opinionId,

        @Schema(description = "수정된 본문", example = "다시 생각해 보니 헤어지는 게 맞습니다")
        String body,

        @Schema(description = "수정 시각", example = "2026-12-18T11:00:00")
        LocalDateTime editedAt
) {
}
