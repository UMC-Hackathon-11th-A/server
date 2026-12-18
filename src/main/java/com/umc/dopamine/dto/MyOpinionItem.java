package com.umc.dopamine.dto;

import java.time.LocalDateTime;

/**
 * 마이페이지의 내가 쓴 의견 목록 항목이다.
 *
 * @author 최준혁
 */
public record MyOpinionItem(
        long opinionId,
        long optionId,
        String optionLabel,
        String body,
        int likeCount,
        boolean isBest,
        LocalDateTime createdAt,
        TrialSummary trial
) {

    public record TrialSummary(long trialId, String title) {
    }
}
