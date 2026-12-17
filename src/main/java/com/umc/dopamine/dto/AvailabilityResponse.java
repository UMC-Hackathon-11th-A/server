package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 아이디·닉네임 중복 확인 응답. 이미 사용 중이면 available 이 false 다.
 */
@Schema(description = "중복 확인 결과")
public record AvailabilityResponse(
        @Schema(description = "사용 가능하면 true, 이미 사용 중이면 false", example = "true")
        boolean available
) {
}
