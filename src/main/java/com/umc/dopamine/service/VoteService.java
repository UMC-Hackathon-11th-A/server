package com.umc.dopamine.service;

import com.umc.dopamine.dto.VoteRequest;
import com.umc.dopamine.dto.VoteResponse;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class VoteService {

    private final TrialRepository trialRepository;
    private final TrialOptionRepository trialOptionRepository;
    private final VoteRepository voteRepository;
    private final VoteTransactionService voteTransactionService;

    public VoteResponse createVote(Long trialId, Long memberId, VoteRequest request) {
        if (request == null || request.optionId() == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "optionId를 입력해 주세요.");
        }
        if (!trialRepository.existsById(trialId)) {
            throw new BusinessException(ErrorCode.TRIAL_NOT_FOUND);
        }
        if (!trialOptionRepository.existsByIdAndTrial_Id(request.optionId(), trialId)) {
            throw new BusinessException(ErrorCode.OPTION_NOT_IN_TRIAL);
        }

        VoteId voteId = new VoteId(trialId, memberId);
        if (voteRepository.existsById(voteId)) {
            throw new BusinessException(ErrorCode.ALREADY_VOTED);
        }
        try {
            return voteTransactionService.createVote(trialId, memberId, request.optionId());
        } catch (DataIntegrityViolationException | ConstraintViolationException e) {
            // 저장·결과 조회 트랜잭션이 롤백된 뒤 실제 투표가 있으면 동시 중복 요청이다.
            // 다른 무결성 오류는 원래 예외로 남긴다.
            if (voteRepository.existsById(voteId)) {
                throw new BusinessException(ErrorCode.ALREADY_VOTED);
            }
            throw e;
        }
    }
}
