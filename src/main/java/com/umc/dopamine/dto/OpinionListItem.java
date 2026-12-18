package com.umc.dopamine.dto;

import java.time.LocalDateTime;

/** 의견 목록의 의견 하나. 답글이면 parentOpinionId에 원댓글 번호가 들어간다. */
public record OpinionListItem(
        Long opinionId,
        Long parentOpinionId,
        String authorNickname,
        FeaturedTitle featuredTitle,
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

    /** 작성자의 대표 칭호. 선택한 칭호가 없거나 탈퇴한 회원이면 목록 항목에서 null이다. */
    public record FeaturedTitle(Long titleId, String name) {
    }
}
