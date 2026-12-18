package com.umc.dopamine.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 전체 칭호 목록과 로그인한 회원의 칭호 상태이다.
 *
 * @author 최준혁
 */
public record TitleListResponse(Long featuredTitleId, List<Item> titles) {

    public record Item(
            Long titleId,
            String name,
            String conditionText,
            boolean earned,
            LocalDateTime earnedAt
    ) {
    }
}
