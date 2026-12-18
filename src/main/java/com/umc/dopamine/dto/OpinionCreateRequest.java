package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "의견 작성 요청")
public record OpinionCreateRequest(
        @Schema(description = "의견 본문. 앞뒤 공백 제거 후 1~300자", example = "저라면 헤어집니다")
        String body,

        @Schema(description = "답글이면 같은 재판의 원댓글 번호. 생략하거나 null이면 원댓글", example = "75", nullable = true)
        Long parentOpinionId
) {
}
