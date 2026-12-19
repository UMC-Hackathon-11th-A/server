package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.MemberTitle;
import com.umc.dopamine.entity.MemberTitleId;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.MemberTitleRepository;
import com.umc.dopamine.repository.TitleRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(properties = {
        "demo.titles-enabled=true",
        "spring.datasource.url=jdbc:h2:mem:demo-titles;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
@Transactional
class DemoTitleControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private TrialOptionRepository trialOptionRepository;
    @Autowired private VoteRepository voteRepository;
    @Autowired private TitleRepository titleRepository;
    @Autowired private MemberTitleRepository memberTitleRepository;

    private TestMember member;

    @BeforeEach
    void setUp() throws Exception {
        member = TestLogin.signUpAndLogin(mvc, "demo01", "시연회원");
    }

    @Test
    void 첫_투표와_첫_의견으로_획득하고_반복해도_최초_획득_시각을_보존한다() throws Exception {
        List<TrialOption> options = createTrial();
        vote(options.getFirst()).andExpect(jsonPath("$.data.earnedTitle").value("아묻따!"));
        LocalDateTime firstEarnedAt = earnedTitle("아묻따!").getEarnedAt();
        vote(createTrial().getFirst()).andExpect(jsonPath("$.data.earnedTitle").value(nullValue()));

        long trialId = options.getFirst().getTrial().getId();
        writeOpinion(trialId).andExpect(jsonPath("$.data.earnedTitle").value("프로 참견러"));
        LocalDateTime secondEarnedAt = earnedTitle("프로 참견러").getEarnedAt();
        writeOpinion(trialId).andExpect(jsonPath("$.data.earnedTitle").value(nullValue()));

        assertThat(earnedTitle("아묻따!").getEarnedAt()).isEqualTo(firstEarnedAt);
        assertThat(earnedTitle("프로 참견러").getEarnedAt()).isEqualTo(secondEarnedAt);
        assertThat(memberTitleRepository.findAllById_MemberId(member.memberId())).hasSize(2);
        mvc.perform(get("/api/members/me/titles").header(HttpHeaders.AUTHORIZATION, member.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.titles[?(@.name == '프로 참견러')].conditionText")
                        .value(contains("의견 1개 작성")))
                .andExpect(jsonPath("$.data.titles[?(@.name == '프로 참견러')].earned")
                        .value(contains(true)));
    }

    @Test
    void 두_표가_모인_선택지의_반대쪽에_한_표를_던지면_독고다이를_획득한다() throws Exception {
        List<TrialOption> options = createTrial();
        TrialOption popular = options.getFirst();
        long trialId = popular.getTrial().getId();
        TestMember firstVoter = TestLogin.signUpAndLogin(mvc, "demo02", "시연둘");
        TestMember secondVoter = TestLogin.signUpAndLogin(mvc, "demo03", "시연셋");
        voteRepository.save(new Vote(trialId, firstVoter.memberId(), popular.getId()));
        voteRepository.save(new Vote(trialId, secondVoter.memberId(), popular.getId()));

        vote(options.getLast()).andExpect(jsonPath("$.data.earnedTitle").value("독고다이"));

        assertThat(earnedTitle("독고다이").getEarnedAt()).isNotNull();
        assertThat(memberTitleRepository.findAllById_MemberId(member.memberId())).hasSize(1);
    }

    private List<TrialOption> createTrial() {
        Trial trial = trialRepository.save(new Trial(member.memberId(), categoryRepository.findAll().getFirst(),
                "시연 재판", "본문"));
        return trialOptionRepository.saveAll(List.of(
                new TrialOption(trial, "찬성", 1),
                new TrialOption(trial, "반대", 2)));
    }

    private ResultActions vote(TrialOption option) throws Exception {
        return mvc.perform(post("/api/trials/{trialId}/votes", option.getTrial().getId())
                        .header(HttpHeaders.AUTHORIZATION, member.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":%d}".formatted(option.getId())))
                .andExpect(status().isCreated());
    }

    private ResultActions writeOpinion(long trialId) throws Exception {
        return mvc.perform(post("/api/trials/{trialId}/opinions", trialId)
                        .header(HttpHeaders.AUTHORIZATION, member.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"제 의견입니다.\"}"))
                .andExpect(status().isCreated());
    }

    private MemberTitle earnedTitle(String name) {
        Long titleId = titleRepository.findByName(name).orElseThrow().getId();
        return memberTitleRepository.findById(new MemberTitleId(member.memberId(), titleId)).orElseThrow();
    }
}
