package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

/** @author 최준혁 */
class ShortFeedRankTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 20, 12, 0);

    @Test
    void 조금_먼저_올라온_인기_재판이_새_재판보다_먼저_올_수_있다() {
        assertThat(FeedService.rankScore(20, NOW.minusMinutes(30), NOW))
                .isGreaterThan(FeedService.rankScore(18, NOW, NOW));
    }

    @Test
    void 인기가_비슷하면_더_최근에_올라온_재판이_먼저_올_수_있다() {
        assertThat(FeedService.rankScore(20, NOW.minusHours(1), NOW))
                .isLessThan(FeedService.rankScore(19, NOW, NOW));
    }
}
