package com.umc.dopamine.dto;

import java.time.LocalDateTime;

public record OpinionListItem(
        Long opinionId,
        String authorNickname,
        Long optionId,
        String optionLabel,
        String body,
        int likeCount,
        boolean liked,
        boolean isBest,
        boolean isMine,
        LocalDateTime createdAt,
        LocalDateTime editedAt
) {
}
