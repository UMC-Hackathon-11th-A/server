package com.umc.dopamine.service;

import com.umc.dopamine.dto.TrialCardResponse;
import com.umc.dopamine.dto.TrialDetailResponse;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import com.umc.dopamine.global.response.PageResponse;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.MemberRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.repository.projection.OptionVoteCount;
import com.umc.dopamine.repository.projection.TrialCount;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 재판 카드·상세 조회. 투표 수·의견 수는 ERD에 집계 컬럼이 없어 votes·opinions에서 계산한다. */
@Service
@RequiredArgsConstructor
public class TrialQueryService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_HOT_TRIALS_SIZE = 20;
    private static final int KEYWORD_MAX_LENGTH = 40;
    private static final int CONTENT_PREVIEW_LENGTH = 100;
    private static final String WITHDRAWN_AUTHOR = "탈퇴한 회원";
    private static final String MASK = "*";

    private final CategoryRepository categoryRepository;
    private final TrialRepository trialRepository;
    private final TrialOptionRepository trialOptionRepository;
    private final VoteRepository voteRepository;
    private final OpinionRepository opinionRepository;
    private final MemberRepository memberRepository;
    private final PopularityScoreCalculator popularityScoreCalculator;

    /** 상세를 열 때마다 조회수를 1 올리고, 올린 값을 응답에 담는다. */
    @Transactional
    public TrialDetailResponse getTrialDetail(Long trialId, Long memberId) {
        if (trialRepository.incrementViewCount(trialId) == 0) {
            throw new BusinessException(ErrorCode.TRIAL_NOT_FOUND);
        }
        return readTrialDetail(trialId, memberId);
    }

    /** 조회수를 올리지 않고 상세 응답만 만든다. 투표 성공 응답처럼 상세를 연 것이 아닌 경우에 쓴다. */
    @Transactional(readOnly = true)
    public TrialDetailResponse readTrialDetail(Long trialId, Long memberId) {
        Trial trial = trialRepository.findById(trialId)
                .orElseThrow(() -> new BusinessException(ErrorCode.TRIAL_NOT_FOUND));
        Long myOptionId = voteRepository.findById(new VoteId(trialId, memberId))
                .map(vote -> vote.getOptionId())
                .orElse(null);
        Map<Long, Long> optionVoteCounts = new HashMap<>();
        for (OptionVoteCount row : voteRepository.countByOption(List.of(trialId))) {
            optionVoteCounts.put(row.getOptionId(), row.getCount());
        }
        long voteCount = optionVoteCounts.values().stream().mapToLong(Long::longValue).sum();
        long opinionCount = opinionRepository.countByTrial(List.of(trialId)).stream()
                .mapToLong(TrialCount::getCount)
                .sum();
        boolean voted = myOptionId != null;
        List<TrialDetailResponse.Option> options = trialOptionRepository
                .findByTrial_IdOrderByDisplayOrderAsc(trialId).stream()
                .map(option -> {
                    Long count = voted ? optionVoteCounts.getOrDefault(option.getId(), 0L) : null;
                    Double ratio = voted ? Math.round(count * 1000.0 / voteCount) / 10.0 : null;
                    return new TrialDetailResponse.Option(
                            option.getId(), option.getLabel(), option.getDisplayOrder(), count, ratio);
                })
                .toList();
        return new TrialDetailResponse(
                trial.getId(), trial.getTitle(), trial.getCategory().getId(), trial.getCategory().getName(),
                authorNicknames(List.of(trial)).get(trial.getAuthorId()),
                voteCount, trial.getViewCount(), opinionCount, voted, trial.getBody(), myOptionId, options);
    }

    /**
     * 재판을 인기순으로 정렬하고 상위 재판만 카드로 변환한다. categoryId가 있으면 그 카테고리 안에서만 고른다.
     *
     * @author 최준혁
     */
    @Transactional(readOnly = true)
    public List<TrialCardResponse> getHotTrials(int size, Long categoryId, Long memberId) {
        if (size < 1 || size > MAX_HOT_TRIALS_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "size는 1~20 사이여야 합니다.");
        }
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        List<Trial> candidates = categoryId == null
                ? trialRepository.findAllWithCategory()
                : trialRepository.findAllByCategoryId(categoryId);
        List<Trial> rankedTrials = sortTrials(candidates, TrialSort.POPULAR);
        return toCards(rankedTrials.subList(0, Math.min(size, rankedTrials.size())), memberId);
    }

    /**
     * 피드에서 정한 순서에 맞춰 현재 페이지의 재판 카드만 조회한다.
     *
     * @author 최준혁
     */
    @Transactional(readOnly = true)
    public List<TrialCardResponse> getCardsInOrder(List<Long> trialIds, Long memberId) {
        if (trialIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Trial> trialsById = new HashMap<>();
        for (Trial trial : trialRepository.findAllWithCategoryByIds(trialIds)) {
            trialsById.put(trial.getId(), trial);
        }
        List<Trial> trials = trialIds.stream()
                .map(trialsById::get)
                .filter(Objects::nonNull)
                .toList();
        return toCards(trials, memberId);
    }

    /**
     * 현재 회원이 작성한 재판을 최신순으로 한 페이지씩 조회한다.
     *
     * @author 최준혁
     */
    @Transactional(readOnly = true)
    public PageResponse<TrialCardResponse> getMyTrials(Long memberId, int page, int size) {
        validatePaging(page, size);
        PageRequest pageRequest = PageRequest.of(page, size);
        long offset = pageRequest.getOffset();
        long totalElements = trialRepository.countByAuthorId(memberId);
        if (offset >= totalElements) {
            return new PageResponse<>(List.of(), page, size, totalElements, false);
        }

        List<Trial> trials = trialRepository.findLatestByAuthorId(memberId, pageRequest);
        List<TrialCardResponse> cards = toCards(trials, memberId);
        return new PageResponse<>(cards, page, size, totalElements, offset + cards.size() < totalElements);
    }

    /** @author 최준혁 */
    @Transactional(readOnly = true)
    public PageResponse<TrialCardResponse> getMyVotedTrials(Long memberId, int page, int size) {
        validatePaging(page, size);
        var votedTrials = trialRepository.findLatestVotedTrials(memberId, PageRequest.of(page, size));
        return new PageResponse<>(
                toCards(votedTrials.getContent(), memberId), page, size, votedTrials.getTotalElements(), votedTrials.hasNext());
    }

    /**
     * 카테고리의 재판 목록을 정렬해서 돌려준다.
     * 인기 점수는 votes·opinions에서 계산하므로 해당 카테고리의 재판을 모두 읽어 메모리에서 정렬한다.
     * TODO: 재판 수가 많아지면 DB 정렬과 페이징으로 바꾼다.
     */
    @Transactional(readOnly = true)
    public PageResponse<TrialCardResponse> getTrialsByCategory(
            Long categoryId, String sort, int page, int size, Long memberId) {
        validatePaging(page, size);
        TrialSort trialSort = TrialSort.from(sort);
        if (!categoryRepository.existsById(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        List<Trial> trials = trialRepository.findAllByCategoryId(categoryId);
        return PageResponse.of(toSortedCards(trials, trialSort, memberId), page, size);
    }

    /**
     * 재판 제목에 검색어가 포함된 재판을 정렬해서 돌려준다. sort가 없으면 인기순이다.
     * categoryId가 있으면 그 카테고리 안에서만 찾는다.
     */
    @Transactional(readOnly = true)
    public PageResponse<TrialCardResponse> searchTrials(
            String keyword, Long categoryId, String sort, int page, int size, Long memberId) {
        validatePaging(page, size);
        TrialSort trialSort = TrialSort.from(sort);
        String trimmedKeyword = keyword.strip();
        if (trimmedKeyword.isEmpty() || trimmedKeyword.length() > KEYWORD_MAX_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "검색어를 1~40자로 입력해 주세요.");
        }
        if (categoryId != null && !categoryRepository.existsById(categoryId)) {
            throw new BusinessException(ErrorCode.CATEGORY_NOT_FOUND);
        }
        List<Trial> trials = trialRepository.searchByTitle(escapeLikePattern(trimmedKeyword), categoryId);
        return PageResponse.of(toSortedCards(trials, trialSort, memberId), page, size);
    }

    /** LIKE 검색에서 %, _ 가 와일드카드가 아니라 글자 그대로 검색되도록 이스케이프한다. */
    private String escapeLikePattern(String keyword) {
        return keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private void validatePaging(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "page는 0 이상, size는 1~50이어야 합니다.");
        }
    }

    private List<TrialCardResponse> toSortedCards(List<Trial> trials, TrialSort sort, Long memberId) {
        return toCards(sortTrials(trials, sort), memberId);
    }

    /**
     * 인기 점수 또는 최신순 기준으로 재판을 정렬한다.
     *
     * @author 최준혁
     */
    private List<Trial> sortTrials(List<Trial> trials, TrialSort sort) {
        Map<Long, Double> scores = sort == TrialSort.POPULAR
                ? popularityScoreCalculator.calculate(trials.stream().map(Trial::getId).toList())
                : Map.of();
        return trials.stream()
                .sorted(comparatorOf(sort, scores))
                .toList();
    }

    /**
     * 주어진 순서대로 재판 카드에 투표 수, 의견 수, 내 투표 여부를 채운다.
     *
     * @author 최준혁
     */
    private List<TrialCardResponse> toCards(List<Trial> trials, Long memberId) {
        if (trials.isEmpty()) {
            return List.of();
        }
        List<Long> trialIds = trials.stream().map(Trial::getId).toList();
        Map<Long, Long> voteCounts = sumVoteCounts(voteRepository.countByOption(trialIds));
        Map<Long, Long> opinionCounts = toCountMap(opinionRepository.countByTrial(trialIds));
        Set<Long> votedTrialIds = new HashSet<>(voteRepository.findVotedTrialIds(memberId, trialIds));
        Map<Long, String> nicknames = authorNicknames(trials);
        return trials.stream()
                .map(trial -> toCard(trial,
                        nicknames.get(trial.getAuthorId()),
                        voteCounts.getOrDefault(trial.getId(), 0L),
                        opinionCounts.getOrDefault(trial.getId(), 0L),
                        votedTrialIds.contains(trial.getId())))
                .toList();
    }

    /** 작성자 번호별로 가린 닉네임을 만든다. 탈퇴했거나 찾을 수 없는 회원은 '탈퇴한 회원'이다. */
    private Map<Long, String> authorNicknames(List<Trial> trials) {
        Set<Long> authorIds = new HashSet<>();
        for (Trial trial : trials) {
            authorIds.add(trial.getAuthorId());
        }
        Map<Long, String> result = new HashMap<>();
        for (Long authorId : authorIds) {
            result.put(authorId, WITHDRAWN_AUTHOR);
        }
        for (Member member : memberRepository.findAllById(authorIds)) {
            if (!member.isDeleted()) {
                result.put(member.getId(), maskNickname(member.getNickname()));
            }
        }
        return result;
    }

    /** 첫 글자만 남기고 나머지 글자 수만큼 *로 바꾼다. (판도라 → 판**) */
    static String maskNickname(String nickname) {
        int length = nickname.codePointCount(0, nickname.length());
        if (length <= 1) {
            return nickname;
        }
        int firstEnd = nickname.offsetByCodePoints(0, 1);
        return nickname.substring(0, firstEnd) + MASK.repeat(length - 1);
    }

    private Map<Long, Long> sumVoteCounts(List<OptionVoteCount> rows) {
        Map<Long, Long> result = new HashMap<>();
        for (OptionVoteCount row : rows) {
            result.merge(row.getTrialId(), row.getCount(), Long::sum);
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

    /** 점수가 같거나 최신순이면 나중에 쓴 재판이 먼저 나온다. */
    private Comparator<Trial> comparatorOf(TrialSort sort, Map<Long, Double> scores) {
        Comparator<Trial> latest = Comparator
                .comparing(Trial::getCreatedAt)
                .thenComparing(Trial::getId)
                .reversed();
        return switch (sort) {
            case LATEST -> latest;
            case POPULAR -> Comparator
                    .comparingDouble((Trial trial) -> scores.getOrDefault(trial.getId(), 0.0))
                    .reversed()
                    .thenComparing(latest);
        };
    }

    private TrialCardResponse toCard(
            Trial trial, String authorNickname, long voteCount, long opinionCount, boolean voted) {
        return new TrialCardResponse(
                trial.getId(),
                trial.getCategory().getId(),
                trial.getCategory().getName(),
                authorNickname,
                trial.getTitle(),
                preview(trial.getBody()),
                voteCount,
                opinionCount,
                trial.getViewCount(),
                voted,
                trial.getCreatedAt());
    }

    private String preview(String body) {
        return body.length() <= CONTENT_PREVIEW_LENGTH ? body : body.substring(0, CONTENT_PREVIEW_LENGTH) + "...";
    }
}
