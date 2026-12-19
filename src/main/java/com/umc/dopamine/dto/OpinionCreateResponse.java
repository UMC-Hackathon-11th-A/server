package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "의견 작성 응답")
public record OpinionCreateResponse(
        @Schema(description = "생성된 의견 번호", example = "77")
        Long opinionId,

        @Schema(description = "재판 번호", example = "12")
        Long trialId,

        @Schema(description = "답글의 원댓글 번호. 원댓글이면 null", example = "75", nullable = true)
        Long parentOpinionId,

        @Schema(description = "내가 투표한 선택지 번호", example = "31")
        Long optionId,

        @Schema(description = "내가 투표한 선택지 이름", example = "반대")
        String optionLabel,

        @Schema(description = "의견 본문", example = "저라면 헤어집니다")
        String body,

        @Schema(description = "활성 좋아요 수(처음에는 0)", example = "0")
        int likeCount,

        @Schema(description = "작성 시각", example = "2026-12-17T11:00:00")
        LocalDateTime createdAt,

        @Schema(description = "이번 의견 작성에서 새로 획득한 칭호 이름", example = "프로 참견러", nullable = true)
        String earnedTitle
) {
}
