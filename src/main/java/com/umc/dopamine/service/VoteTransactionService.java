package com.umc.dopamine.service;

import com.umc.dopamine.dto.TrialDetailResponse;
import com.umc.dopamine.dto.VoteResponse;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.entity.Vote;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 투표 저장과 성공 응답에 필요한 조회·조립을 한 트랜잭션에서 수행한다. */
@Service
@RequiredArgsConstructor
public class VoteTransactionService {

    private final EntityManager entityManager;
    private final TrialQueryService trialQueryService;
    private final DemoTitleService demoTitleService;

    @Transactional
    public VoteResponse createVote(Long trialId, Long memberId, Long optionId) {
        Optional<Member> recipient = demoTitleService.lockRecipient(memberId);
        entityManager.persist(new Vote(trialId, memberId, optionId));
        entityManager.flush();

        TrialDetailResponse detail = trialQueryService.readTrialDetail(trialId, memberId);
        String earnedTitle = recipient.flatMap(member -> demoTitleService.awardAfterVote(member, detail)).orElse(null);
        return new VoteResponse(detail.trialId(), detail.myOptionId(), detail.voteCount(),
                detail.options().stream()
                        .map(option -> new VoteResponse.Option(
                                option.optionId(), option.label(), option.voteCount(), option.voteRatio()))
                        .toList(), earnedTitle);
    }
}
