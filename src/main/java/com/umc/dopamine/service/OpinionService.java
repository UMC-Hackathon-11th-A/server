package com.umc.dopamine.service;

import com.umc.dopamine.dto.MyOpinionItem;
import com.umc.dopamine.dto.OpinionLikeResponse;
import com.umc.dopamine.dto.OpinionListItem;
import com.umc.dopamine.dto.OpinionListResponse;
import com.umc.dopamine.dto.OpinionListResponse.DeletedParent;
import com.umc.dopamine.dto.OpinionListResponse.OptionOpinionCount;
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
import java.util.Map;
import java.util.Objects;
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
    private final TitleAwardService titleAwardService;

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
        OpinionLikeResponse response = likeResponse(opinionId, true);
        titleAwardService.awardAfterLike(opinion);
        return response;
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

    /**
     * 재판의 원댓글과 답글을 조회한다. parentOpinionId가 있으면 그 원댓글의 답글만 돌려준다.
     * 필터 칩에 쓰는 전체·선택지별 의견 수는 필터와 관계없이 재판 전체 기준으로 함께 내려준다.
     */
    public OpinionListResponse getOpinions(Long memberId, Long trialId, String sort, Long optionId,
            Long parentOpinionId, int page, int size) {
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
        if (parentOpinionId != null) {
            validateParent(trialId, parentOpinionId);
        }

        long offset = (long) page * size;
        long totalElements = opinionQueryRepository.countByTrial(trialId, optionId, parentOpinionId);
        List<OpinionListItem> content = offset >= totalElements
                ? List.of()
                : opinionQueryRepository.findPage(
                        trialId, optionId, parentOpinionId, memberId, latestFirst, size, offset);
        return new OpinionListResponse(content, page, size, totalElements, offset + size < totalElements,
                opinionQueryRepository.countByTrial(trialId, null, null), countByOption(trialId),
                findDeletedParents(trialId, content));
    }

    private List<DeletedParent> findDeletedParents(long trialId, List<OpinionListItem> content) {
        List<Long> parentIds = content.stream()
                .map(OpinionListItem::parentOpinionId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (parentIds.isEmpty()) {
            return List.of();
        }
        return opinionRepository.findAllById(parentIds).stream()
                .filter(parent -> parent.getTrialId().equals(trialId)
                        && !parent.isReply() && parent.getDeletedAt() != null)
                .map(parent -> new DeletedParent(parent.getId(), "삭제된 의견입니다"))
                .toList();
    }

    /** 표시 순서대로 모든 선택지의 의견 수를 돌려준다. 의견이 없는 선택지는 0이다. */
    private List<OptionOpinionCount> countByOption(Long trialId) {
        Map<Long, Long> counts = opinionQueryRepository.countByOption(trialId);
        return trialOptionRepository.findByTrial_IdOrderByDisplayOrderAsc(trialId).stream()
                .map(option -> new OptionOpinionCount(option.getId(), counts.getOrDefault(option.getId(), 0L)))
                .toList();
    }

    /** 삭제된 원댓글의 기존 답글도 조회할 수 있다. */
    private void validateParent(Long trialId, Long parentOpinionId) {
        Opinion parent = opinionRepository.findById(parentOpinionId)
                .orElseThrow(() -> new BusinessException(ErrorCode.OPINION_NOT_FOUND));
        if (!parent.getTrialId().equals(trialId) || parent.isReply()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "부모 의견은 같은 재판의 원댓글이어야 합니다.");
        }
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
