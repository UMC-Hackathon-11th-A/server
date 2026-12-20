package com.umc.dopamine.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TrialDetailControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private OpinionRepository opinionRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private TrialOptionRepository trialOptionRepository;
    @Autowired private VoteRepository voteRepository;

    private TestMember me;
    private Category category;
    private Trial trial;
    private TrialOption first;
    private TrialOption second;
    private String body;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "detail01", "상세러");
        category = categoryRepository.findAll().get(0);
        body = "긴 본문입니다. ".repeat(20);
        trial = trialRepository.save(new Trial(me.memberId(), category, "상세 조회 재판", body));
        // 저장 순서와 표시 순서를 다르게 만들어 정렬을 검증한다.
        second = trialOptionRepository.save(new TrialOption(trial, "두 번째", 2));
        first = trialOptionRepository.save(new TrialOption(trial, "첫 번째", 1));
    }

    @Test
    void 작성자_닉네임은_가려서_보이고_상세를_열_때마다_조회수가_1씩_오른다() throws Exception {
        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorNickname").value("상**"))
                .andExpect(jsonPath("$.data.opinionCount").value(0))
                .andExpect(jsonPath("$.data.viewCount").value(1));

        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(2));
    }

    @Test
    void 상세와_미리보기는_투표_전에도_삭제되지_않은_의견과_답글_수를_제공한다() throws Exception {
        Opinion parent = opinionRepository.save(new Opinion(trial.getId(), me.memberId(), "원댓글"));
        opinionRepository.save(new Opinion(trial.getId(), me.memberId(), "다른 원댓글"));
        opinionRepository.save(new Opinion(trial.getId(), me.memberId(), parent.getId(), "답글", null));
        parent.delete(LocalDateTime.now());

        mockMvc.perform(get("/api/trials/{trialId}/preview", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voted").value(false))
                .andExpect(jsonPath("$.data.opinionCount").value(2));

        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voted").value(false))
                .andExpect(jsonPath("$.data.opinionCount").value(2));
    }

    @Test
    void 미리보기는_조회수를_올리지_않고_투표_전_선택지별_결과를_숨긴다() throws Exception {
        vote(101L, first);

        mockMvc.perform(get("/api/trials/{trialId}/preview", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.body").value(body))
                .andExpect(jsonPath("$.data.viewCount").value(0))
                .andExpect(jsonPath("$.data.options[0].voteCount").value(nullValue()))
                .andExpect(jsonPath("$.data.options[0].voteRatio").value(nullValue()));

        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.viewCount").value(1));
    }

    @Test
    void 투표_전에는_본문과_전체_투표수는_보이고_선택지별_결과는_null이다() throws Exception {
        vote(101L, first);
        vote(102L, first);

        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.trialId").value(trial.getId()))
                .andExpect(jsonPath("$.data.title").value(trial.getTitle()))
                .andExpect(jsonPath("$.data.categoryId").value(category.getId()))
                .andExpect(jsonPath("$.data.categoryName").value(category.getName()))
                .andExpect(jsonPath("$.data.body").value(body))
                .andExpect(jsonPath("$.data.voteCount").value(2))
                .andExpect(jsonPath("$.data.voted").value(false))
                .andExpect(jsonPath("$.data.myOptionId").value(nullValue()))
                .andExpect(jsonPath("$.data.options.length()").value(2))
                .andExpect(jsonPath("$.data.options[0].optionId").value(first.getId()))
                .andExpect(jsonPath("$.data.options[0].label").value("첫 번째"))
                .andExpect(jsonPath("$.data.options[0].displayOrder").value(1))
                .andExpect(jsonPath("$.data.options[1].optionId").value(second.getId()))
                .andExpect(jsonPath("$.data.options[0].voteCount").value(nullValue()))
                .andExpect(jsonPath("$.data.options[0].voteRatio").value(nullValue()))
                .andExpect(jsonPath("$.data.options[1].voteCount").value(nullValue()))
                .andExpect(jsonPath("$.data.options[1].voteRatio").value(nullValue()));
    }

    @Test
    void 투표_후에는_내_선택과_득표수_소수_첫째자리_득표율을_보인다() throws Exception {
        vote(me.memberId(), second);
        vote(101L, first);
        vote(102L, first);

        mockMvc.perform(get("/api/trials/{trialId}", trial.getId())
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.voteCount").value(3))
                .andExpect(jsonPath("$.data.voted").value(true))
                .andExpect(jsonPath("$.data.body").value(body))
                .andExpect(jsonPath("$.data.myOptionId").value(second.getId()))
                .andExpect(jsonPath("$.data.options[0].voteCount").value(2))
                .andExpect(jsonPath("$.data.options[0].voteRatio").value(66.7))
                .andExpect(jsonPath("$.data.options[1].voteCount").value(1))
                .andExpect(jsonPath("$.data.options[1].voteRatio").value(33.3));
    }

    @Test
    void 없는_재판은_404_TRIAL_NOT_FOUND() throws Exception {
        mockMvc.perform(get("/api/trials/{trialId}", trial.getId() + 999)
                        .header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRIAL_NOT_FOUND"));
    }

    @Test
    void 로그인하지_않으면_401_UNAUTHORIZED() throws Exception {
        mockMvc.perform(get("/api/trials/{trialId}", trial.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private void vote(Long voterId, TrialOption option) {
        voteRepository.save(new Vote(trial.getId(), voterId, option.getId()));
    }
}
