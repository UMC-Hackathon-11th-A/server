package com.umc.dopamine.service;

import com.umc.dopamine.dto.OpinionBodyRequest;
import com.umc.dopamine.dto.OpinionCreateRequest;
import com.umc.dopamine.dto.OpinionCreateResponse;
import com.umc.dopamine.dto.OpinionUpdateResponse;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 의견 작성·수정. 목록·좋아요·삭제는 OpinionService가 맡는다. */
@Service
@RequiredArgsConstructor
public class OpinionWriteService {

    private static final int BODY_MAX_LENGTH = 300;
    static final String PARENT_INVALID_MESSAGE = "부모 의견은 같은 재판의 원댓글이어야 합니다.";

    private final TrialRepository trialRepository;
    private final TrialOptionRepository trialOptionRepository;
    private final VoteRepository voteRepository;
    private final OpinionRepository opinionRepository;
    private final Clock clock;
    private final DemoTitleService demoTitleService;

    /**
     * 투표한 회원만 의견을 쓸 수 있고, 의견에는 내가 투표한 선택지가 붙는다. 같은 재판에 여러 번 쓸 수 있다.
     * parentOpinionId가 있으면 같은 재판의 원댓글에 다는 답글이다.
     */
    @Transactional
    public OpinionCreateResponse createOpinion(Long memberId, Long trialId, OpinionCreateRequest request) {
        String body = validateBody(request == null ? null : request.body());
        Optional<Member> recipient = demoTitleService.lockRecipient(memberId);
        if (!trialRepository.existsById(trialId)) {
            throw new BusinessException(ErrorCode.TRIAL_NOT_FOUND);
        }
        Vote vote = voteRepository.findById(new VoteId(trialId, memberId))
                .orElseThrow(() -> new BusinessException(ErrorCode.VOTE_REQUIRED));
        TrialOption option = trialOptionRepository.findById(vote.getOptionId())
                .orElseThrow(() -> new BusinessException(ErrorCode.INTERNAL_ERROR));

        Long parentOpinionId = request.parentOpinionId();
        if (parentOpinionId != null) {
            validateParent(trialId, parentOpinionId);
        }

        Opinion opinion = opinionRepository.save(
                new Opinion(trialId, memberId, parentOpinionId, body, LocalDateTime.now(clock)));
        String earnedTitle = recipient.flatMap(demoTitleService::awardAfterOpinion).orElse(null);
        return new OpinionCreateResponse(opinion.getId(), trialId, parentOpinionId,
                option.getId(), option.getLabel(), opinion.getBody(), 0, opinion.getCreatedAt(), earnedTitle);
    }

    /** 부모는 삭제되지 않은 같은 재판의 원댓글이어야 한다. 답글의 답글은 만들 수 없다. */
    private void validateParent(Long trialId, Long parentOpinionId) {
        Opinion parent = opinionRepository.findById(parentOpinionId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.OPINION_NOT_FOUND));
        if (!parent.getTrialId().equals(trialId) || parent.isReply()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, PARENT_INVALID_MESSAGE);
        }
    }

    /** 본인이 쓴 의견만 수정할 수 있다. 삭제된 의견은 없는 것으로 본다. */
    @Transactional
    public OpinionUpdateResponse updateOpinion(Long memberId, Long opinionId, OpinionBodyRequest request) {
        String body = validateBody(request == null ? null : request.body());
        Opinion opinion = opinionRepository.findByIdForUpdate(opinionId)
                .filter(found -> found.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.OPINION_NOT_FOUND));
        if (!opinion.getAuthorId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "본인이 쓴 의견만 수정할 수 있습니다.");
        }
        opinion.edit(body, LocalDateTime.now(clock));
        return new OpinionUpdateResponse(opinion.getId(), opinion.getBody(), opinion.getEditedAt());
    }

    /** 앞뒤 공백을 제거한 본문을 돌려준다. 비었거나 300자를 넘으면 예외를 던진다. */
    static String validateBody(String rawBody) {
        String body = rawBody == null ? "" : rawBody.strip();
        if (body.isEmpty() || body.length() > BODY_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "의견을 1~300자로 입력해 주세요.");
        }
        return body;
    }
}
