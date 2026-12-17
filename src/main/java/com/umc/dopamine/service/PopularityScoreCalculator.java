package com.umc.dopamine.service;

import com.umc.dopamine.repository.OpinionLikeRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.repository.projection.OptionVoteCount;
import com.umc.dopamine.repository.projection.TrialCount;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 재판별 인기 점수(기능명세서 S102)를 계산한다. 게시판 인기순과 홈 뜨거운 재판, 숏폼이 같은 점수를 쓴다.
 * 인기 점수 = 투표 수 + 3 × 의견 수 + 의견 좋아요 수 + 50 × 박빙도 (최근 24시간 기준)
 */
@Component
@RequiredArgsConstructor
public class PopularityScoreCalculator {

    static final Duration WINDOW = Duration.ofHours(24);
    static final int OPINION_WEIGHT = 3;
    static final int CLOSENESS_WEIGHT = 50;

    private final VoteRepository voteRepository;
    private final OpinionRepository opinionRepository;
    private final OpinionLikeRepository opinionLikeRepository;
    private final Clock clock;

    /** 주어진 재판들의 인기 점수를 계산한다. 활동이 없는 재판은 0점이다. */
    public Map<Long, Double> calculate(Collection<Long> trialIds) {
        Map<Long, Double> scores = new HashMap<>();
        if (trialIds.isEmpty()) {
            return scores;
        }
        LocalDateTime since = LocalDateTime.now(clock).minus(WINDOW);
        Map<Long, List<Long>> optionCounts = groupVoteCounts(voteRepository.countByOptionSince(trialIds, since));
        Map<Long, Long> opinionCounts = toCountMap(opinionRepository.countByTrialSince(trialIds, since));
        Map<Long, Long> likeCounts = toCountMap(opinionLikeRepository.countActiveByTrialSince(trialIds, since));

        for (Long trialId : trialIds) {
            scores.put(trialId, score(
                    optionCounts.getOrDefault(trialId, List.of()),
                    opinionCounts.getOrDefault(trialId, 0L),
                    likeCounts.getOrDefault(trialId, 0L)));
        }
        return scores;
    }

    /** 선택지별 득표 수, 의견 수, 의견 좋아요 수로 점수를 계산한다. */
    static double score(List<Long> optionVoteCounts, long opinionCount, long likeCount) {
        long voteCount = optionVoteCounts.stream().mapToLong(Long::longValue).sum();
        return voteCount
                + (double) OPINION_WEIGHT * opinionCount
                + likeCount
                + CLOSENESS_WEIGHT * calculateCloseness(optionVoteCounts);
    }

    /**
     * 박빙도 = 1 - (1위 득표율 - 2위 득표율) / 100 (득표율은 % 단위). 투표가 없으면 0이다.
     * 득표가 없는 선택지는 목록에 없으므로 2위 득표율은 0으로 본다.
     */
    static double calculateCloseness(List<Long> optionVoteCounts) {
        long total = optionVoteCounts.stream().mapToLong(Long::longValue).sum();
        if (total == 0) {
            return 0;
        }
        List<Long> sorted = new ArrayList<>(optionVoteCounts);
        sorted.sort(Collections.reverseOrder());
        double first = sorted.get(0) * 100.0 / total;
        double second = sorted.size() > 1 ? sorted.get(1) * 100.0 / total : 0;
        return 1 - (first - second) / 100.0;
    }

    private Map<Long, List<Long>> groupVoteCounts(List<OptionVoteCount> rows) {
        Map<Long, List<Long>> result = new HashMap<>();
        for (OptionVoteCount row : rows) {
            result.computeIfAbsent(row.getTrialId(), key -> new ArrayList<>()).add(row.getCount());
        }
        return result;
    }

    private Map<Long, Long> toCountMap(List<TrialCount> rows) {
        Map<Long, Long> result = new HashMap<>();
        for (TrialCount row : rows) {
            result.put(row.getTrialId(), row.getCount());
        }
        return result;
    }
}
