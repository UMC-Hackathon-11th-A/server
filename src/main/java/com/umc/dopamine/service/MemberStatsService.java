package com.umc.dopamine.service;

import com.umc.dopamine.dto.MemberStatsResponse;
import com.umc.dopamine.entity.LevelRule;
import com.umc.dopamine.repository.LevelRuleRepository;
import com.umc.dopamine.repository.OpinionLikeRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TrialRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원의 현재 활동을 집계하고 받은 좋아요 수에 맞는 레벨을 조회한다.
 *
 * @author 최준혁
 */
@Service
@RequiredArgsConstructor
public class MemberStatsService {

    private final TrialRepository trialRepository;
    private final OpinionRepository opinionRepository;
    private final OpinionLikeRepository opinionLikeRepository;
    private final LevelRuleRepository levelRuleRepository;

    @Transactional(readOnly = true)
    public MemberStatsResponse getStats(Long memberId) {
        long trialCount = trialRepository.countByAuthorId(memberId);
        long opinionCount = opinionRepository.countByAuthorIdAndDeletedAtIsNull(memberId);
        long receivedLikeCount = opinionLikeRepository.countReceivedActiveLikes(memberId);

        List<LevelRule> rules = levelRuleRepository.findAllByOrderByMinLikesAsc();
        int nextRuleIndex = 0;
        while (nextRuleIndex < rules.size() && rules.get(nextRuleIndex).getMinLikes() <= receivedLikeCount) {
            nextRuleIndex++;
        }
        if (nextRuleIndex == 0) {
            throw new IllegalStateException("현재 누적 좋아요 수에 맞는 레벨 기준이 없습니다.");
        }
        LevelRule currentRule = rules.get(nextRuleIndex - 1);
        Integer nextLevelMinLikes = nextRuleIndex == rules.size() ? null : rules.get(nextRuleIndex).getMinLikes();
        return new MemberStatsResponse(
                trialCount, opinionCount, receivedLikeCount, currentRule.getLevelNo(), currentRule.getRankName(),
                currentRule.getMinLikes(), nextLevelMinLikes);
    }
}
