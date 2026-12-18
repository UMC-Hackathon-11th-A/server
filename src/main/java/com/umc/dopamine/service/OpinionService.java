package com.umc.dopamine.service;

import com.umc.dopamine.dto.MyOpinionItem;
import com.umc.dopamine.dto.OpinionLikeResponse;
import com.umc.dopamine.dto.OpinionListItem;
import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.OpinionLike;
import com.umc.dopamine.entity.OpinionLikeId;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.response.PageResponse;
import com.umc.dopamine.repository.OpinionLikeRepository;
import com.umc.dopamine.repository.OpinionQueryRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OpinionService {

    private static final int MAX_PAGE_SIZE = 50;

    private final TrialRepository trialRepository;
    private final TrialOptionRepository trialOptionRepository;
    private final VoteRepository voteRepository;
    private final OpinionQueryRepository opinionQueryRepository;
    private final OpinionRepository opinionRepository;
    private final OpinionLikeRepository opinionLikeRepository;
    private final Clock clock;

    @Transactional
    public OpinionLikeResponse likeOpinion(Long memberId, Long opinionId) {
        Opinion opinion = findActiveOpinionForUpdate(opinionId);
        if (opinion.getAuthorId().equals(memberId)) {
            throw new BusinessException(ErrorCode.SELF_LIKE_NOT_ALLOWED);
        }
        if (!voteRepository.existsById(new VoteId(opinion.getTrialId(), memberId))) {
            throw new BusinessException(ErrorCode.VOTE_REQUIRED, "투표한 뒤에 좋아요를 누를 수 있습니다.");
        }

        OpinionLike like = opinionLikeRepository.findById(new OpinionLikeId(opinionId, memberId)).orElse(null);
        if (like == null) {
            opinionLikeRepository.save(new OpinionLike(
                    opinionId, memberId, opinion.getTrialId(), opinion.getAuthorId(), LocalDateTime.now(clock)));
        } else if (like.getCancelledAt() != null) {
            like.reactivate(LocalDateTime.now(clock));
        }
        return likeResponse(opinionId, true);
    }

    @Transactional
    public OpinionLikeResponse cancelOpinionLike(Long memberId, Long opinionId) {
        findActiveOpinionForUpdate(opinionId);
        opinionLikeRepository.findById(new OpinionLikeId(opinionId, memberId))
                .filter(like -> like.getCancelledAt() == null)
                .ifPresent(like -> like.cancel(LocalDateTime.now(clock)));
        return likeResponse(opinionId, false);
    }

    @Transactional
    public void deleteOpinion(Long memberId, Long opinionId) {
        Opinion opinion = findActiveOpinionForUpdate(opinionId);
        if (!opinion.getAuthorId().equals(memberId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "본인이 쓴 의견만 삭제할 수 있습니다.");
        }
        opinion.delete(LocalDateTime.now(clock));
    }

    public PageResponse<OpinionListItem> getOpinions(
            Long memberId, Long trialId, String sort, Long optionId, int page, int size) {
        validatePaging(page, size);
        boolean latestFirst = switch (sort) {
            case "recommended" -> false;
            case "latest" -> true;
            default -> throw new BusinessException(ErrorCode.INVALID_SORT);
        };
        if (!trialRepository.existsById(trialId)) {
            throw new BusinessException(ErrorCode.TRIAL_NOT_FOUND);
        }
        if (!voteRepository.existsById(new VoteId(trialId, memberId))) {
            throw new BusinessException(ErrorCode.VOTE_REQUIRED, "투표한 뒤에 의견을 볼 수 있습니다.");
        }
        if (optionId != null) {
            trialOptionRepository.findById(optionId)
                    .filter(option -> trialId.equals(option.getTrial().getId()))
                    .orElseThrow(() -> new BusinessException(ErrorCode.OPTION_NOT_IN_TRIAL));
        }

        long offset = (long) page * size;
        long totalElements = opinionQueryRepository.countByTrial(trialId, optionId);
        List<OpinionListItem> content = offset >= totalElements
                ? List.of()
                : opinionQueryRepository.findPage(trialId, optionId, memberId, latestFirst, size, offset);
        return new PageResponse<>(content, page, size, totalElements, offset + size < totalElements);
    }

    /**
     * 로그인한 회원이 쓴 활성 의견을 최신순으로 조회한다.
     *
     * @author 최준혁
     */
    public PageResponse<MyOpinionItem> getMyOpinions(Long memberId, int page, int size) {
        validatePaging(page, size);
        long offset = (long) page * size;
        long totalElements = opinionQueryRepository.countByAuthor(memberId);
        List<MyOpinionItem> content = offset >= totalElements
                ? List.of()
                : opinionQueryRepository.findMyOpinions(memberId, size, offset);
        return new PageResponse<>(content, page, size, totalElements, offset + size < totalElements);
    }

    private Opinion findActiveOpinionForUpdate(Long opinionId) {
        return opinionRepository.findByIdForUpdate(opinionId)
                .filter(opinion -> opinion.getDeletedAt() == null)
                .orElseThrow(() -> new BusinessException(ErrorCode.OPINION_NOT_FOUND));
    }

    private OpinionLikeResponse likeResponse(Long opinionId, boolean liked) {
        int likeCount = Math.toIntExact(opinionLikeRepository.countActiveByOpinionId(opinionId));
        return new OpinionLikeResponse(opinionId, likeCount, liked);
    }

    private void validatePaging(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "page는 0 이상, size는 1~50이어야 합니다.");
        }
    }
}
