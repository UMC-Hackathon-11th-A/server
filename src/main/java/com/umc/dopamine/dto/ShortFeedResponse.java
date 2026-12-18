package com.umc.dopamine.dto;

import java.util.List;

/**
 * 숏폼 카드 한 묶음과 다음 페이지 커서이다.
 *
 * @author 최준혁
 */
public record ShortFeedResponse(List<TrialCardResponse> content, String nextCursor) {
}
