package com.umc.dopamine.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 좋아요한 의견 목록의 응답 형식.
 *
 * @author 최준혁
 */
public record LikedOpinionResponse(
        List<Item> content,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {

    public record Item(
            long opinionId,
            String body,
            String authorNickname,
            int likeCount,
            LocalDateTime likedAt,
            TrialSummary trial
    ) {
    }

    public record TrialSummary(long trialId, String title) {
    }
}
