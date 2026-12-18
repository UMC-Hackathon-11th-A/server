package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "재판 카드")
public record TrialCardResponse(
        @Schema(description = "재판 번호", example = "12")
        Long trialId,

        @Schema(description = "카테고리 번호", example = "2")
        Long categoryId,

        @Schema(description = "카테고리 이름", example = "연애")
        String categoryName,

        @Schema(description = "작성자 닉네임(첫 글자만 남기고 가림). 탈퇴한 회원이면 '탈퇴한 회원'", example = "판**")
        String authorNickname,

        @Schema(description = "재판 질문", example = "카톡 읽씹 3시간, 이별 사유 된다?")
        String title,

        @Schema(description = "본문 앞부분", example = "사귄 지 200일 된 애인이 제 카톡을 3시간째 읽고 답이 없어요.")
        String contentPreview,

        @Schema(description = "참여 수(투표 수)", example = "2031")
        long voteCount,

        @Schema(description = "의견 수(삭제된 의견 제외)", example = "402")
        long opinionCount,

        @Schema(description = "조회수(상세를 연 횟수)", example = "5120")
        long viewCount,

        @Schema(description = "내가 이미 투표했는지", example = "false")
        boolean voted,

        @Schema(description = "작성 시각", example = "2026-12-17T10:30:00")
        LocalDateTime createdAt
) {
}
