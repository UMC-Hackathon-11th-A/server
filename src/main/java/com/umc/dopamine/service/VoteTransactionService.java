package com.umc.dopamine.service;

import com.umc.dopamine.dto.TrialDetailResponse;
import com.umc.dopamine.dto.VoteResponse;
import com.umc.dopamine.entity.Vote;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 투표 저장과 성공 응답에 필요한 조회·조립을 한 트랜잭션에서 수행한다. */
@Service
@RequiredArgsConstructor
public class VoteTransactionService {

    private final EntityManager entityManager;
    private final TrialQueryService trialQueryService;

    @Transactional
    public VoteResponse createVote(Long trialId, Long memberId, Long optionId) {
        entityManager.persist(new Vote(trialId, memberId, optionId));
        entityManager.flush();

        TrialDetailResponse detail = trialQueryService.readTrialDetail(trialId, memberId);
        return new VoteResponse(detail.trialId(), detail.myOptionId(), detail.voteCount(),
                detail.options().stream()
                        .map(option -> new VoteResponse.Option(
                                option.optionId(), option.label(), option.voteCount(), option.voteRatio()))
                        .toList());
    }
}
