package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.offset;

import java.util.List;
import org.junit.jupiter.api.Test;

class PopularityScoreCalculatorTest {

    @Test
    void 투표가_없으면_박빙도는_0() {
        assertThat(PopularityScoreCalculator.calculateCloseness(List.of())).isEqualTo(0);
    }

    @Test
    void 반반이면_박빙도는_1() {
        assertThat(PopularityScoreCalculator.calculateCloseness(List.of(5L, 5L))).isEqualTo(1.0);
    }

    @Test
    void 한쪽에만_몰리면_박빙도는_0() {
        assertThat(PopularityScoreCalculator.calculateCloseness(List.of(7L))).isEqualTo(0.0);
    }

    @Test
    void 선택지가_여럿이면_상위_두_선택지의_차이로_계산한다() {
        // 득표율 50%, 30%, 20% -> 1 - (50 - 30) / 100
        assertThat(PopularityScoreCalculator.calculateCloseness(List.of(5L, 3L, 2L))).isCloseTo(0.8, offset(1e-9));
    }

    @Test
    void 인기_점수는_투표_수에_의견_3배와_좋아요_박빙도_50배를_더한다() {
        // 투표 4건(2:2) + 의견 3개 x 3 + 좋아요 5 + 박빙도 1 x 50 = 4 + 9 + 5 + 50
        assertThat(PopularityScoreCalculator.score(List.of(2L, 2L), 3, 5)).isCloseTo(68.0, offset(1e-9));
    }

    @Test
    void 활동이_없으면_점수는_0() {
        assertThat(PopularityScoreCalculator.score(List.of(), 0, 0)).isEqualTo(0.0);
    }
}
