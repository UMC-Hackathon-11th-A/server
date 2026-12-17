package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "재판 작성 응답")
public record TrialCreateResponse(
        @Schema(description = "생성된 재판 번호", example = "12")
        Long trialId
) {
}
