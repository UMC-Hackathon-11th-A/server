package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.repository.projection.OptionVoteCount;
import com.umc.dopamine.service.TrialQueryService;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(webEnvironment = WebEnvironment.MOCK,
        properties = "spring.datasource.url=jdbc:h2:mem:vote_controller_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class VoteControllerTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private TrialOptionRepository trialOptionRepository;
    @MockitoSpyBean private VoteRepository voteRepository;
    @MockitoSpyBean private TrialQueryService trialQueryService;

    private TestMember me;
    private Trial trial;
    private TrialOption first;
    private TrialOption second;

    @BeforeEach
    void setUp() throws Exception {
        int number = SEQUENCE.incrementAndGet();
        me = TestLogin.signUpAndLogin(mockMvc, "vote%03d".formatted(number), "투표자" + number);
        Category category = categoryRepository.findAll().get(0);
        trial = trialRepository.save(new Trial(me.memberId(), category, "투표 API 재판", "재판 본문 전체입니다."));
        second = trialOptionRepository.save(new TrialOption(trial, "두 번째", 2));
        first = trialOptionRepository.save(new TrialOption(trial, "첫 번째", 1));
    }

    @Test
    void 성공하면_201과_표시_순서대로_득표수와_비율을_반환한다() throws Exception {
        vote(1001L, first);
        vote(1002L, first);

        submit(second.getId())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("CREATED"))
                .andExpect(jsonPath("$.message").value("투표가 완료되었습니다."))
                .andExpect(jsonPath("$.data.trialId").value(trial.getId()))
                .andExpect(jsonPath("$.data.myOptionId").value(second.getId()))
                .andExpect(jsonPath("$.data.voteCount").value(3))
                .andExpect(jsonPath("$.data.body").doesNotExist())
                .andExpect(jsonPath("$.data.options.length()").value(2))
                .andExpect(jsonPath("$.data.options[0].optionId").value(first.getId()))
                .andExpect(jsonPath("$.data.options[0].label").value("첫 번째"))
                .andExpect(jsonPath("$.data.options[0].voteCount").value(2))
                .andExpect(jsonPath("$.data.options[0].voteRatio").value(66.7))
                .andExpect(jsonPath("$.data.options[1].optionId").value(second.getId()))
                .andExpect(jsonPath("$.data.options[1].voteCount").value(1))
                .andExpect(jsonPath("$.data.options[1].voteRatio").value(33.3));
    }

    @Test
    void optionId가_없으면_400_INVALID_INPUT() throws Exception {
        submitBody("{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("optionId를 입력해 주세요."));
        submitBody("{\"optionId\":null}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("optionId를 입력해 주세요."));
    }

    @Test
    void 없는_선택지와_다른_재판의_선택지는_400_OPTION_NOT_IN_TRIAL() throws Exception {
        submit(999999L)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OPTION_NOT_IN_TRIAL"))
                .andExpect(jsonPath("$.message").value("이 재판의 선택지가 아닙니다."));

        Trial another = trialRepository.save(new Trial(me.memberId(), trial.getCategory(), "다른 재판", "다른 본문"));
        TrialOption anotherOption = trialOptionRepository.save(new TrialOption(another, "다른 선택지", 1));
        submit(anotherOption.getId())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OPTION_NOT_IN_TRIAL"));
    }

    @Test
    void 없는_재판은_404_TRIAL_NOT_FOUND() throws Exception {
        mockMvc.perform(post("/api/trials/{trialId}/votes", trial.getId() + 999999)
                        .header(HttpHeaders.AUTHORIZATION, me.authorization())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":" + first.getId() + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRIAL_NOT_FOUND"));
    }

    @Test
    void 인증하지_않으면_401_UNAUTHORIZED() throws Exception {
        mockMvc.perform(post("/api/trials/{trialId}/votes", trial.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"optionId\":" + first.getId() + "}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 같은_재판에_다시_투표하면_409이고_기존_선택은_유지된다() throws Exception {
        submit(first.getId()).andExpect(status().isCreated());
        submit(second.getId())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALREADY_VOTED"))
                .andExpect(jsonPath("$.message").value("이미 투표한 재판입니다."));

        assertThat(voteRepository.findById(new VoteId(trial.getId(), me.memberId())))
                .get().extracting(Vote::getOptionId).isEqualTo(first.getId());
        assertThat(totalVotes()).isEqualTo(1);
    }

    @Test
    void 결과_조회가_실패하면_투표_저장도_롤백된다() throws Exception {
        VoteId voteId = new VoteId(trial.getId(), me.memberId());
        doAnswer(invocation -> {
            // 같은 트랜잭션에서는 INSERT가 이미 보이지만, 뒤따르는 오류로 전체가 롤백되어야 한다.
            assertThat(voteRepository.existsById(voteId)).isTrue();
            throw new IllegalStateException("결과 조회 실패");
        }).when(trialQueryService).readTrialDetail(trial.getId(), me.memberId());

        submit(first.getId())
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));

        assertThat(voteRepository.existsById(voteId)).isFalse();
        assertThat(totalVotes()).isZero();
    }

    @Test
    void 동시_중복_제출은_서로_다른_트랜잭션에서_하나만_저장한다() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch bothChecked = new CountDownLatch(2);
        CountDownLatch allowInsert = new CountDownLatch(1);
        AtomicInteger checkCalls = new AtomicInteger();
        // 테스트에서만 중복 여부 조회 직후 두 요청을 멈춘다. 둘 다 false를 확인한 뒤 INSERT를 경쟁한다.
        doAnswer(invocation -> {
            boolean exists = voteRepository.findById((VoteId) invocation.getArgument(0)).isPresent();
            if (checkCalls.incrementAndGet() <= 2) {
                assertThat(exists).isFalse();
                bothChecked.countDown();
                if (!allowInsert.await(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("두 요청의 저장 경쟁을 시작하지 못했습니다.");
                }
            }
            return exists;
        }).when(voteRepository).existsById(any(VoteId.class));
        try {
            Future<MvcResult> firstRequest = executor.submit(() -> submitAtSameTime(start, first.getId()));
            Future<MvcResult> secondRequest = executor.submit(() -> submitAtSameTime(start, second.getId()));
            start.countDown();
            assertThat(bothChecked.await(10, TimeUnit.SECONDS)).isTrue();
            allowInsert.countDown();
            MvcResult a = firstRequest.get(15, TimeUnit.SECONDS);
            MvcResult b = secondRequest.get(15, TimeUnit.SECONDS);
            List<Integer> statuses = List.of(a.getResponse().getStatus(), b.getResponse().getStatus());
            List<String> codes = List.of(
                    JsonPath.read(a.getResponse().getContentAsString(), "$.code"),
                    JsonPath.read(b.getResponse().getContentAsString(), "$.code"));
            assertThat(statuses).containsExactlyInAnyOrder(201, 409);
            assertThat(codes).containsExactlyInAnyOrder("CREATED", "ALREADY_VOTED");
            assertThat(totalVotes()).isEqualTo(1);
        } finally {
            allowInsert.countDown();
            executor.shutdownNow();
        }
    }

    @Test
    void 투표_후_상세_조회에서_내_선택과_결과가_보인다() throws Exception {
        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voted").value(false))
                .andExpect(jsonPath("$.data.myOptionId").value(nullValue()))
                .andExpect(jsonPath("$.data.options[0].voteCount").value(nullValue()));

        submit(second.getId()).andExpect(status().isCreated());

        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voted").value(true))
                .andExpect(jsonPath("$.data.myOptionId").value(second.getId()))
                .andExpect(jsonPath("$.data.voteCount").value(1))
                .andExpect(jsonPath("$.data.options[0].voteCount").value(0))
                .andExpect(jsonPath("$.data.options[0].voteRatio").value(0.0))
                .andExpect(jsonPath("$.data.options[1].voteCount").value(1))
                .andExpect(jsonPath("$.data.options[1].voteRatio").value(100.0));
    }

    @Test
    void 투표해도_조회수는_오르지_않는다() throws Exception {
        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(jsonPath("$.data.viewCount").value(1));

        submit(first.getId()).andExpect(status().isCreated());

        assertThat(trialRepository.findById(trial.getId())).get()
                .extracting(Trial::getViewCount).isEqualTo(1L);
        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(jsonPath("$.data.viewCount").value(2));
    }

    private ResultActions submit(Long optionId) throws Exception {
        return submitBody("{\"optionId\":" + optionId + "}");
    }

    private ResultActions submitBody(String body) throws Exception {
        return mockMvc.perform(post("/api/trials/{trialId}/votes", trial.getId())
                .header(HttpHeaders.AUTHORIZATION, me.authorization())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private MvcResult submitAtSameTime(CountDownLatch start, Long optionId) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        return submit(optionId).andReturn();
    }

    private void vote(Long voterId, TrialOption option) {
        voteRepository.save(new Vote(trial.getId(), voterId, option.getId()));
    }

    private long totalVotes() {
        return voteRepository.countByOption(List.of(trial.getId())).stream()
                .mapToLong(OptionVoteCount::getCount).sum();
    }
}
