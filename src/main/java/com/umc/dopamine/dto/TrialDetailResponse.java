package com.umc.dopamine.dto;

import java.util.List;

/**
 * 재판 상세 조회 응답.
 * 투표 전에는 내 선택과 선택지별 득표 수·득표율을 null로 내려준다.
 */
public record TrialDetailResponse(
        Long trialId,
        String title,
        Long categoryId,
        String categoryName,
        long voteCount,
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