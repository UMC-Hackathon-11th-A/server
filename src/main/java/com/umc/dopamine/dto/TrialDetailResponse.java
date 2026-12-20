package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 재판 상세 조회 응답.
 * 투표 전에는 내 선택과 선택지별 득표 수·득표율을 null로 내려준다.
 * authorNickname은 첫 글자만 남기고 가린 닉네임이고, viewCount는 이번 조회를 포함한 조회수다.
 *
 * @author 최준혁
 */
public record TrialDetailResponse(
        Long trialId,
        String title,
        Long categoryId,
        String categoryName,
        String authorNickname,
        long voteCount,
        long viewCount,
        @Schema(description = "삭제되지 않은 의견과 답글의 전체 수. 투표 전에도 제공한다.", example = "128")
        long opinionCount,
        boolean voted,
        String body,
        Long myOptionId,
        List<Option> options
) {
    public record Option(
            Long optionId,
            String label,
            int displayOrder,
            Long voteCount,
            Double voteRatio
    ) {
    }
}
