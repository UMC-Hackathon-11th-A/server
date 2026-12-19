package com.umc.dopamine.service;

import static com.umc.dopamine.entity.TitleRule.*;

import com.umc.dopamine.dto.TrialDetailResponse;
import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.Title;
import com.umc.dopamine.entity.TitleRule;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.repository.OpinionQueryRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TitleAwardQueryRepository;
import com.umc.dopamine.repository.TitleRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 칭호 목록을 초기화하고 실제 투표·의견·공감 활동에 따라 칭호를 지급한다.
 *
 * @author 최준혁
 */
@Service
@RequiredArgsConstructor
public class TitleAwardService implements ApplicationRunner {

    private final OpinionRepository opinionRepository;
    private final OpinionQueryRepository opinionQueryRepository;
    private final TitleRepository titleRepository;
    private final TitleAwardQueryRepository awardQueries;
    private final Clock clock;

    @Override
    public void run(ApplicationArguments args) {
        for (TitleRule rule : TitleRule.values()) {
            Title title = titleRepository.findByName(rule.getTitleName()).orElse(null);
            if (title == null) {
                try {
                    titleRepository.saveAndFlush(new Title(rule.getTitleName(), rule.getConditionText()));
                } catch (DataIntegrityViolationException exception) {
                    if (titleRepository.findByName(rule.getTitleName()).isEmpty()) {
                        throw exception;
                    }
                }
            } else if (!title.getConditionText().equals(rule.getConditionText())) {
                title.updateConditionText(rule.getConditionText());
                titleRepository.save(title);
            }
        }
        awardQueries.backfillFeaturedTitles();
    }

    public String awardAfterVote(Long voterId, Trial trial, TrialDetailResponse detail) {
        long myVotes = detail.options().stream()
                .filter(option -> option.optionId().equals(detail.myOptionId()))
                .map(TrialDetailResponse.Option::voteCount)
                .findFirst().orElseThrow();
        long otherVotes = detail.voteCount() - myVotes;
        Long authorId = trial.getAuthorId();

        Map<Long, Set<TitleRule>> awards = new TreeMap<>();
        if (myVotes > otherVotes && opinionRepository.countByAuthorIdAndDeletedAtIsNull(voterId) == 0) {
            add(awards, voterId, NO_ARGUMENT);
        }
        if (detail.voteCount() >= 3 && myVotes <= otherVotes / 2) {
            add(awards, voterId, MINORITY);
        }
        if (detail.voteCount() >= 3 && awardQueries.countPopularTrials(authorId, 3) >= 2) {
            add(awards, authorId, FACTORY);
        }
        if (detail.options().size() == 2 && myVotes == otherVotes) {
            add(awards, authorId, BALANCE);
            if (detail.voteCount() >= 4) {
                add(awards, voterId, COMEBACK_VOTER);
                for (Long opinionAuthor : opinionQueryRepository.findTopAuthorsForOption(
                        trial.getId(), detail.myOptionId(), 2)) {
                    add(awards, opinionAuthor, OBJECTION);
                }
            }
        }

        String earnedTitle = null;
        for (var award : awards.entrySet()) {
            List<String> titles = grant(award.getKey(), award.getValue());
            if (voterId.equals(award.getKey()) && !titles.isEmpty()) {
                earnedTitle = titles.getFirst();
            }
        }
        return earnedTitle;
    }

    public String awardAfterOpinion(Opinion opinion) {
        Long authorId = opinion.getAuthorId();
        Set<TitleRule> rules = EnumSet.of(COMMENTER);
        if (opinion.isReply()) {
            if (opinionRepository.countByAuthorIdAndTrialIdAndParentOpinionIdIsNotNullAndDeletedAtIsNull(
                    authorId, opinion.getTrialId()) >= 2) {
                rules.add(CHAOS);
            }
        } else {
            if (awardQueries.countCommentedCategories(authorId) >= 2) {
                rules.add(TOURIST);
            }
            if (awardQueries.countUnlikedComments(authorId) >= 3) {
                rules.add(UNNOTICED);
            }
        }
        List<String> titles = grant(authorId, rules);
        return titles.isEmpty() ? null : titles.getFirst();
    }

    public void awardAfterLike(Opinion opinion) {
        Long authorId = opinion.getAuthorId();
        if (awardQueries.countOpposingLikes(authorId) >= 2) {
            grant(authorId, EnumSet.of(PERSUADER));
        }
    }

    private void add(Map<Long, Set<TitleRule>> awards, Long memberId, TitleRule rule) {
        awards.computeIfAbsent(memberId, ignored -> EnumSet.noneOf(TitleRule.class)).add(rule);
    }

    private List<String> grant(Long memberId, Set<TitleRule> rules) {
        List<String> granted = new ArrayList<>();
        for (TitleRule rule : rules) {
            Title title = titleRepository.findByName(rule.getTitleName()).orElseThrow();
            if (awardQueries.insertAward(memberId, title.getId(), LocalDateTime.now(clock))) {
                if (granted.isEmpty()) {
                    awardQueries.selectFirstEarnedTitle(memberId);
                }
                granted.add(title.getName());
            }
        }
        return granted;
    }
}
