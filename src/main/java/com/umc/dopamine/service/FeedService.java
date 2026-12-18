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
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    private static final int RANDOM_CARD_COUNT = 3;
    private static final int PRIORITY_CARD_COUNT = ShortFeedCursorStore.PAGE_SIZE - RANDOM_CARD_COUNT;
    private static final Duration FRESHNESS_WINDOW = Duration.ofHours(24);
    private static final double MAX_FRESHNESS_SCORE = 5.0;
    private static final Comparator<RankedTrial> PRIORITY_ORDER = Comparator.comparingDouble(RankedTrial::score)
            .thenComparing(RankedTrial::createdAt)
            .thenComparing(RankedTrial::trialId)
            .reversed();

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
                ? cursorStore.firstPage(memberId, categoryId, arrangePages(rankCandidates(categoryId)))
                : cursorStore.nextPage(memberId, categoryId, cursor);
        return new ShortFeedResponse(trialQueryService.getCardsInOrder(page.trialIds(), memberId), page.nextCursor());
    }

    private List<Long> rankCandidates(Long categoryId) {
        LocalDateTime cutoff = LocalDateTime.now(clock);
        List<TrialFeedCandidate> candidates = trialRepository.findFeedCandidates(categoryId, cutoff);
        List<Long> trialIds = candidates.stream().map(TrialFeedCandidate::getTrialId).toList();
        Map<Long, Double> popularityScores = popularityScoreCalculator.calculate(trialIds);

        return candidates.stream()
                .map(candidate -> new RankedTrial(
                        candidate.getTrialId(),
                        candidate.getCreatedAt(),
                        popularityScores.getOrDefault(candidate.getTrialId(), 0.0)
                                + freshnessScore(candidate.getCreatedAt(), cutoff)))
                .sorted(PRIORITY_ORDER)
                .map(RankedTrial::trialId)
                .toList();
    }

    private double freshnessScore(LocalDateTime createdAt, LocalDateTime cutoff) {
        double ageSeconds = Duration.between(createdAt, cutoff).toMillis() / 1000.0;
        double freshness = Math.max(0.0, 1.0 - ageSeconds / FRESHNESS_WINDOW.toSeconds());
        return MAX_FRESHNESS_SCORE * freshness;
    }

    /**
     * 우선 순서와 무작위 순서에서 이미 고른 재판을 건너뛰며 한 묶음씩 구성한다.
     *
     * @author 최준혁
     */
    private List<Long> arrangePages(List<Long> rankedIds) {
        LinkedHashSet<Long> remaining = new LinkedHashSet<>(rankedIds);
        List<Long> shuffledIds = new ArrayList<>(rankedIds);
        Collections.shuffle(shuffledIds);
        Iterator<Long> randomIds = shuffledIds.iterator();
        List<Long> orderedIds = new ArrayList<>(rankedIds.size());

        while (!remaining.isEmpty()) {
            for (int i = 0; i < PRIORITY_CARD_COUNT && !remaining.isEmpty(); i++) {
                orderedIds.add(remaining.removeFirst());
            }
            for (int selected = 0; selected < RANDOM_CARD_COUNT && !remaining.isEmpty();) {
                Long trialId = randomIds.next();
                if (remaining.remove(trialId)) {
                    orderedIds.add(trialId);
                    selected++;
                }
            }
        }
        return orderedIds;
    }

    private record RankedTrial(Long trialId, LocalDateTime createdAt, double score) {
    }
}
