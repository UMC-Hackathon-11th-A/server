package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.MemberTitle;
import com.umc.dopamine.entity.MemberTitleId;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.FeaturedTitleRepository;
import com.umc.dopamine.repository.MemberTitleRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TitleAwardQueryRepository;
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

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:h2:mem:title-awards;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Transactional
class TitleAwardControllerTest {

    @Autowired private MockMvc mvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private TrialOptionRepository trialOptionRepository;
    @Autowired private VoteRepository voteRepository;
    @Autowired private TitleRepository titleRepository;
    @Autowired private FeaturedTitleRepository featuredTitleRepository;
    @Autowired private TitleAwardQueryRepository awardQueries;
    @Autowired private MemberTitleRepository memberTitleRepository;
    @Autowired private OpinionRepository opinionRepository;

    private TestMember member;

    @BeforeEach
    void setUp() throws Exception {
        member = TestLogin.signUpAndLogin(mvc, "demo01", "시연회원");
    }

    @Test
    void 첫_투표와_첫_의견으로_획득하고_반복해도_최초_획득_시각을_보존한다() throws Exception {
        mvc.perform(get("/api/members/me/titles").header(HttpHeaders.AUTHORIZATION, member.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.titles", hasSize(11)))
                .andExpect(jsonPath("$.data.titles[?(@.earned == true)]", hasSize(0)));
        List<TrialOption> options = createTrial();
        vote(options.getFirst()).andExpect(jsonPath("$.data.earnedTitle").value("아묻따!"));
        Long firstTitleId = earnedTitle("아묻따!").getId().titleId();
        expectFeaturedTitle(firstTitleId);
        LocalDateTime firstEarnedAt = earnedTitle("아묻따!").getEarnedAt();
        vote(createTrial().getFirst()).andExpect(jsonPath("$.data.earnedTitle").value(nullValue()));

        long trialId = options.getFirst().getTrial().getId();
        writeOpinion(trialId).andExpect(jsonPath("$.data.earnedTitle").value("프로 참견러"));
        expectFeaturedTitle(firstTitleId);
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
        Long secondTitleId = earnedTitle("프로 참견러").getId().titleId();
        mvc.perform(put("/api/members/me/featured-title")
                        .header(HttpHeaders.AUTHORIZATION, member.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"titleId\":%d}".formatted(secondTitleId)))
                .andExpect(status().isOk());
        vote(createTrial().getFirst());
        awardQueries.backfillFeaturedTitles();
        expectFeaturedTitle(secondTitleId);
    }

    @Test
    void 기존_회원의_비어있는_대표_칭호만_첫_획득_칭호로_채운다() throws Exception {
        List<TrialOption> options = createTrial();
        vote(options.getFirst());
        writeOpinion(options.getFirst().getTrial().getId());
        featuredTitleRepository.deleteById(member.memberId());
        featuredTitleRepository.flush();

        awardQueries.backfillFeaturedTitles();
        expectFeaturedTitle(earnedTitle("아묻따!").getId().titleId());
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

    @Test
    void 같은_재판의_답글과_여러_카테고리의_원댓글은_활동_칭호를_지급한다() throws Exception {
        List<Category> categories = categoryRepository.findAll();
        TrialOption first = createTrial(categories.getFirst()).getFirst();
        TrialOption second = createTrial(categories.get(1)).getFirst();
        long firstId = first.getTrial().getId();
        long secondId = second.getTrial().getId();
        vote(first);
        vote(second);

        writeOpinion(firstId);
        Long parent = opinionRepository.findAll().getFirst().getId();
        writeReply(firstId, parent).andExpect(jsonPath("$.data.earnedTitle").value(nullValue()));
        writeReply(firstId, parent).andExpect(jsonPath("$.data.earnedTitle").value("혼돈의 제보자"));
        writeOpinion(secondId).andExpect(jsonPath("$.data.earnedTitle").value("제가 LA에 있을때…"));
        writeOpinion(firstId).andExpect(jsonPath("$.data.earnedTitle").value("배설가"));
    }

    @Test
    void 다른_편의_공감과_동률을_만든_투표는_서로_다른_회원에게_칭호를_지급한다() throws Exception {
        List<TrialOption> options = createTrial();
        TrialOption first = options.getFirst();
        TrialOption opposite = options.getLast();
        long trialId = first.getTrial().getId();
        vote(first);
        writeOpinion(trialId);
        Long opinionId = opinionRepository.findAll().getFirst().getId();

        TestMember one = TestLogin.signUpAndLogin(mvc, "demo04", "시연넷");
        TestMember two = TestLogin.signUpAndLogin(mvc, "demo05", "시연다섯");
        TestMember tieVoter = TestLogin.signUpAndLogin(mvc, "demo06", "시연여섯");
        vote(one, opposite);
        assertThat(earnedTitle("황밸").getEarnedAt()).isNotNull();
        vote(two, opposite);
        like(one, opinionId);
        like(two, opinionId);
        assertThat(earnedTitle("도를 아십니까?").getEarnedAt()).isNotNull();
        Long objectionId = titleRepository.findByName("이의 있음!").orElseThrow().getId();
        assertThat(memberTitleRepository.existsById(new MemberTitleId(member.memberId(), objectionId))).isFalse();

        vote(tieVoter, first).andExpect(jsonPath("$.data.earnedTitle").value("계란으로 바위를…"));
        assertThat(earnedTitle("이의 있음!").getEarnedAt()).isNotNull();
    }

    @Test
    void 내가_작성한_재판_두_개에_각각_세_표가_모이면_안건_공장을_획득한다() throws Exception {
        TestMember one = TestLogin.signUpAndLogin(mvc, "demo07", "시연일곱");
        TestMember two = TestLogin.signUpAndLogin(mvc, "demo08", "시연여덟");
        for (int i = 0; i < 2; i++) {
            TrialOption option = createTrial().getFirst();
            vote(one, option);
            vote(two, option);
            vote(option);
        }
        assertThat(earnedTitle("안건 공장").getEarnedAt()).isNotNull();
    }

    private List<TrialOption> createTrial() {
        return createTrial(categoryRepository.findAll().getFirst());
    }

    private List<TrialOption> createTrial(Category category) {
        Trial trial = trialRepository.save(new Trial(member.memberId(), category, "시연 재판", "본문"));
        return trialOptionRepository.saveAll(List.of(
                new TrialOption(trial, "찬성", 1),
                new TrialOption(trial, "반대", 2)));
    }

    private ResultActions vote(TrialOption option) throws Exception {
        return vote(member, option);
    }

    private ResultActions vote(TestMember voter, TrialOption option) throws Exception {
        return mvc.perform(post("/api/trials/{trialId}/votes", option.getTrial().getId())
                        .header(HttpHeaders.AUTHORIZATION, voter.authorization())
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

    private ResultActions writeReply(long trialId, Long parent) throws Exception {
        return mvc.perform(post("/api/trials/{trialId}/opinions", trialId)
                        .header(HttpHeaders.AUTHORIZATION, member.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"body\":\"제 답글입니다.\",\"parentOpinionId\":%d}".formatted(parent)))
                .andExpect(status().isCreated());
    }

    private void like(TestMember voter, Long opinionId) throws Exception {
        mvc.perform(put("/api/opinions/{opinionId}/like", opinionId)
                        .header(HttpHeaders.AUTHORIZATION, voter.authorization()))
                .andExpect(status().isOk());
    }

    private MemberTitle earnedTitle(String name) {
        Long titleId = titleRepository.findByName(name).orElseThrow().getId();
        return memberTitleRepository.findById(new MemberTitleId(member.memberId(), titleId)).orElseThrow();
    }

    private void expectFeaturedTitle(Long titleId) throws Exception {
        mvc.perform(get("/api/members/me/titles").header(HttpHeaders.AUTHORIZATION, member.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.featuredTitleId").value(titleId));
    }
}
