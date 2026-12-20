package com.umc.dopamine.service;

import com.umc.dopamine.dto.ShortFeedResponse;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.projection.TrialFeedCandidate;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 숏폼에 노출할 재판의 순서를 정하고 페이지를 조회한다.
 *
 * @author 최준혁
 */
@Service
@RequiredArgsConstructor
public class FeedService {

    private static final int SCAN_BATCH_SIZE = 40;
    private static final int RANK_BATCH_SIZE = 500;
    private static final Duration FRESHNESS_WINDOW = Duration.ofHours(24);
    private static final double POPULARITY_WEIGHT = 0.52;
    private static final double FRESHNESS_WEIGHT = 0.48;
    private static final double POPULARITY_HALF_SCORE = 10.0;
    private static final Comparator<RankedTrial> SCORE_ORDER = Comparator.comparingDouble(RankedTrial::score)
            .thenComparing(RankedTrial::createdAt)
            .thenComparing(RankedTrial::trialId)
            .reversed();
    private static final Comparator<RankedTrial> PRIORITY_ORDER = Comparator.comparing(RankedTrial::voted)
            .thenComparing(SCORE_ORDER);

    private final Clock clock;
    private final CategoryRepository categoryRepository;
    private final TrialRepository trialRepository;
    private final TrialQueryService trialQueryService;
    private final PopularityScoreCalculator popularityScoreCalculator;
    private final ShortFeedCursorStore cursorStore;

    @Transactional(readOnly = true)
    public ShortFeedResponse getShorts(Long memberId, Long categoryId, String cursor) {
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        ShortFeedCursorStore.Page page = cursor == null
                ? firstPage(memberId, categoryId)
                : nextPage(memberId, cursorStore.resume(memberId, categoryId, cursor));
        return new ShortFeedResponse(trialQueryService.getCardsInOrder(page.trialIds(), memberId), page.nextCursor());
    }

    private ShortFeedCursorStore.Page firstPage(Long memberId, Long categoryId) {
        List<TrialFeedCandidate> candidates = trialRepository.findFeedCandidates(categoryId, memberId);
        int unvotedCount = (int) candidates.stream().filter(candidate -> !candidate.getVoted()).count();
        return cursorStore.firstPage(memberId, categoryId, rankCandidates(candidates), unvotedCount);
    }

    private List<Long> rankCandidates(List<TrialFeedCandidate> candidates) {
        LocalDateTime cutoff = LocalDateTime.now(clock);
        List<Long> trialIds = candidates.stream().map(TrialFeedCandidate::getTrialId).toList();
        Map<Long, Double> popularityScores = new HashMap<>();
        for (int start = 0; start < trialIds.size(); start += RANK_BATCH_SIZE) {
            int end = start + Math.min(RANK_BATCH_SIZE, trialIds.size() - start);
            popularityScores.putAll(popularityScoreCalculator.calculate(trialIds.subList(start, end)));
        }

        return candidates.stream()
                .map(candidate -> new RankedTrial(
                        candidate.getTrialId(),
                        candidate.getCreatedAt(),
                        rankScore(popularityScores.getOrDefault(candidate.getTrialId(), 0.0),
                                candidate.getCreatedAt(), cutoff),
                        candidate.getVoted()))
                .sorted(PRIORITY_ORDER)
                .map(RankedTrial::trialId)
                .toList();
    }

    static double rankScore(double popularity, LocalDateTime createdAt, LocalDateTime cutoff) {
        double ageSeconds = Math.max(0, Duration.between(createdAt, cutoff).toMillis() / 1000.0);
        double freshness = Math.max(0.0, 1.0 - ageSeconds / FRESHNESS_WINDOW.toSeconds());
        double normalizedPopularity = popularity / (popularity + POPULARITY_HALF_SCORE);
        return POPULARITY_WEIGHT * normalizedPopularity + FRESHNESS_WEIGHT * freshness;
    }

    /**
     * 스냅샷의 투표 상태와 달라졌거나 사라진 재판을 건너뛴다.
     * 미투표 구간을 다 읽으면 같은 페이지에서 투표 완료 구간을 이어서 확인한다.
     *
     * @author 최준혁
     */
    private ShortFeedCursorStore.Page nextPage(Long memberId, ShortFeedCursorStore.Window window) {
        List<Long> trialIds = window.trialIds();
        List<Long> visibleIds = new ArrayList<>(ShortFeedCursorStore.PAGE_SIZE);
        for (int start = window.offset(); start < trialIds.size();) {
            boolean voted = start >= window.unvotedCount();
            int groupEnd = voted ? trialIds.size() : window.unvotedCount();
            int end = start + Math.min(SCAN_BATCH_SIZE, groupEnd - start);
            Set<Long> eligible = Set.copyOf(trialRepository.findFeedIdsByVoteStatus(
                    trialIds.subList(start, end), memberId, voted));
            for (int index = start; index < end; index++) {
                Long trialId = trialIds.get(index);
                if (eligible.contains(trialId)) {
                    if (visibleIds.size() == ShortFeedCursorStore.PAGE_SIZE) {
                        return window.page(visibleIds, index);
                    }
                    visibleIds.add(trialId);
                }
            }
            start = end;
        }
        return window.page(visibleIds, trialIds.size());
    }

    private record RankedTrial(Long trialId, LocalDateTime createdAt, double score, boolean voted) {
    }
}
