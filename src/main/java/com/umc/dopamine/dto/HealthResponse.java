package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "서버 상태 응답")
public record HealthResponse(
        @Schema(description = "서버 상태", example = "UP")
        String status
) {

    public static HealthResponse up() {
        return new HealthResponse("UP");
    }
}
