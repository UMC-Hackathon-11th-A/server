package com.umc.dopamine.dto;

/**
 * 마이페이지에 표시할 내 활동 수와 레벨 정보이다.
 *
 * @author 최준혁
 */
public record MemberStatsResponse(
        long trialCount,
        long opinionCount,
        long receivedLikeCount,
        int level,
        String rankName,
        int currentLevelMinLikes,
        Integer nextLevelMinLikes
) {
}
