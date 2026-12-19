package com.umc.dopamine.service;

import com.umc.dopamine.dto.TrialDetailResponse;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.entity.MemberTitle;
import com.umc.dopamine.entity.MemberTitleId;
import com.umc.dopamine.entity.Title;
import com.umc.dopamine.repository.MemberRepository;
import com.umc.dopamine.repository.MemberTitleRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TitleRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 발표 환경에서 적은 활동으로 획득할 수 있는 칭호를 지급한다.
 *
 * @author 최준혁
 */
@Service
public class DemoTitleService implements ApplicationRunner {

    private final MemberRepository memberRepository;
    private final MemberTitleRepository memberTitleRepository;
    private final OpinionRepository opinionRepository;
    private final TitleRepository titleRepository;
    private final Clock clock;
    private final boolean enabled;

    public DemoTitleService(
            MemberRepository memberRepository,
            MemberTitleRepository memberTitleRepository,
            OpinionRepository opinionRepository,
            TitleRepository titleRepository,
            Clock clock,
            @Value("${demo.titles-enabled:false}") boolean enabled
    ) {
        this.memberRepository = memberRepository;
        this.memberTitleRepository = memberTitleRepository;
        this.opinionRepository = opinionRepository;
        this.titleRepository = titleRepository;
        this.clock = clock;
        this.enabled = enabled;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled) {
            return;
        }
        for (Rule rule : Rule.values()) {
            if (titleRepository.findByName(rule.titleName).isPresent()) {
                continue;
            }
            try {
                titleRepository.saveAndFlush(new Title(rule.titleName, rule.serviceCondition));
            } catch (DataIntegrityViolationException exception) {
                if (titleRepository.findByName(rule.titleName).isEmpty()) {
                    throw exception;
                }
            }
        }
    }

    /**
     * 투표·의견 저장 전에 회원을 잠가 같은 회원의 동시 지급을 순서대로 처리한다.
     *
     * @author 최준혁
     */
    public Optional<Member> lockRecipient(Long memberId) {
        if (!enabled) {
            return Optional.empty();
        }
        return memberRepository.findByIdForUpdate(memberId).filter(member -> !member.isDeleted());
    }

    public Optional<String> awardAfterVote(Member member, TrialDetailResponse detail) {
        long myVotes = detail.options().stream()
                .filter(option -> option.optionId().equals(detail.myOptionId()))
                .map(TrialDetailResponse.Option::voteCount)
                .findFirst()
                .orElseThrow();
        long otherVotes = detail.voteCount() - myVotes;
        if (myVotes > otherVotes && opinionRepository.countByAuthorIdAndDeletedAtIsNull(member.getId()) == 0) {
            return award(member, Rule.NO_ARGUMENT);
        }
        if (detail.voteCount() >= 3 && myVotes <= otherVotes / 2) {
            return award(member, Rule.MINORITY);
        }
        return Optional.empty();
    }

    public Optional<String> awardAfterOpinion(Member member) {
        return award(member, Rule.COMMENTER);
    }

    public String getConditionText(Title title) {
        if (!enabled) {
            return title.getConditionText();
        }
        return Arrays.stream(Rule.values())
                .filter(rule -> rule.titleName.equals(title.getName()))
                .findFirst()
                .map(rule -> rule.demoCondition)
                .orElse(title.getConditionText());
    }

    private Optional<String> award(Member member, Rule rule) {
        Title title = titleRepository.findByName(rule.titleName).orElseThrow();
        MemberTitleId id = new MemberTitleId(member.getId(), title.getId());
        if (memberTitleRepository.existsById(id)) {
            return Optional.empty();
        }
        memberTitleRepository.save(new MemberTitle(member, title, LocalDateTime.now(clock)));
        return Optional.of(title.getName());
    }

    private enum Rule {
        NO_ARGUMENT("아묻따!", "댓글 작성 횟수 대비 승리 횟수 많음", "작성한 의견 없이 앞서는 선택지에 투표"),
        MINORITY("독고다이", "득표율 10% 미만의 선택지에 투표한 재판 3개 이상",
                "3표 이상인 재판에서 득표율이 3분의 1 이하인 선택지에 투표"),
        COMMENTER("프로 참견러", "댓글 100개 이상 작성", "의견 1개 작성");

        private final String titleName;
        private final String serviceCondition;
        private final String demoCondition;

        Rule(String titleName, String serviceCondition, String demoCondition) {
            this.titleName = titleName;
            this.serviceCondition = serviceCondition;
            this.demoCondition = demoCondition;
        }
    }
}
