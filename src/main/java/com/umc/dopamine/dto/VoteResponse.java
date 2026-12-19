package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record VoteResponse(
        Long trialId,
        Long myOptionId,
        long voteCount,
        List<Option> options,
        @Schema(description = "이번 투표에서 새로 획득한 칭호 이름", example = "아묻따!", nullable = true)
        String earnedTitle
) {

    public record Option(Long optionId, String label, long voteCount, double voteRatio) {
    }
}
