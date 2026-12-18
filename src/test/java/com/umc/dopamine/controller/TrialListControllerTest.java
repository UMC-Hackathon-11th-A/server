package com.umc.dopamine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.OpinionRepository;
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
class TrialListControllerTest {

    private static final long OPTION_A = 101L;
    private static final long OPTION_B = 102L;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TrialRepository trialRepository;

    @Autowired
    private VoteRepository voteRepository;

    @Autowired
    private OpinionRepository opinionRepository;

    private TestMember me;
    private long meId;
    private Category category;
    private Trial first;
    private Trial second;
    private Trial third;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "list01", "목록러");
        meId = me.memberId();
        category = categoryRepository.findAll().stream()
                .filter(c -> c.getName().equals("연애")).findFirst().orElseThrow();
        first = saveTrial("첫 번째 재판");
        second = saveTrial("두 번째 재판");
        third = saveTrial("세 번째 재판");
    }

    @Test
    void 최신순은_나중에_쓴_재판이_먼저_나온다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("세 번째 재판"))
                .andExpect(jsonPath("$.data.content[1].title").value("두 번째 재판"))
                .andExpect(jsonPath("$.data.content[2].title").value("첫 번째 재판"))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 인기순은_기본값이며_투표가_많은_재판이_먼저_나온다() throws Exception {
        vote(first, 10L, OPTION_A);
        vote(second, 11L, OPTION_A);
        vote(second, 12L, OPTION_B);
        vote(second, 13L, OPTION_B);

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("두 번째 재판"))
                .andExpect(jsonPath("$.data.content[0].voteCount").value(3))
                .andExpect(jsonPath("$.data.content[1].title").value("첫 번째 재판"))
                .andExpect(jsonPath("$.data.content[2].title").value("세 번째 재판"))
                .andExpect(jsonPath("$.data.content[2].voteCount").value(0));
    }

    @Test
    void 인기순은_의견_수와_박빙도까지_합산한_점수가_높은_재판이_먼저_나온다() throws Exception {
        // 첫 번째: 투표 4건이 모두 같은 선택지 -> 4 + 박빙도 0
        for (long voter = 10; voter < 14; voter++) {
            vote(first, voter, OPTION_A);
        }
        // 두 번째: 투표 2건이 반반 -> 2 + 50 = 52
        vote(second, 10L, OPTION_A);
        vote(second, 11L, OPTION_B);
        // 세 번째: 투표 없이 의견 3개 -> 9
        for (int i = 0; i < 3; i++) {
            opinionRepository.save(new Opinion(third.getId(), 10L, "의견 " + i));
        }

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("두 번째 재판"))
                .andExpect(jsonPath("$.data.content[1].title").value("세 번째 재판"))
                .andExpect(jsonPath("$.data.content[2].title").value("첫 번째 재판"));
    }

    @Test
    void 인기순은_24시간_이전_활동을_점수에_넣지_않는다() throws Exception {
        LocalDateTime old = LocalDateTime.now().minusHours(25);
        voteRepository.save(new Vote(first.getId(), 10L, OPTION_A, old));
        voteRepository.save(new Vote(first.getId(), 11L, OPTION_B, old));
        voteRepository.save(new Vote(second.getId(), 12L, OPTION_A));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("두 번째 재판"))
                // 점수는 낮아도 참여 수(voteCount)는 전체 투표 기준이다.
                .andExpect(jsonPath("$.data.content[1].title").value("세 번째 재판"))
                .andExpect(jsonPath("$.data.content[2].title").value("첫 번째 재판"))
                .andExpect(jsonPath("$.data.content[2].voteCount").value(2));
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/trials").param("categoryId", category.getId().toString()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void sort가_close이면_INVALID_SORT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "close"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void 카드에_내_투표_여부와_삭제되지_않은_의견_수가_담긴다() throws Exception {
        vote(first, meId, OPTION_A);
        opinionRepository.save(new Opinion(first.getId(), meId, "남은 의견"));
        Opinion deleted = opinionRepository.save(new Opinion(first.getId(), meId, "삭제된 의견"));
        deleted.delete(LocalDateTime.now());

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "popular"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].trialId").value(first.getId()))
                .andExpect(jsonPath("$.data.content[0].voted").value(true))
                .andExpect(jsonPath("$.data.content[0].opinionCount").value(1))
                .andExpect(jsonPath("$.data.content[0].categoryName").value("연애"))
                .andExpect(jsonPath("$.data.content[1].voted").value(false));
    }

    @Test
    void 카드에_가린_작성자_닉네임과_조회수가_담긴다() throws Exception {
        trialRepository.incrementViewCount(first.getId());
        trialRepository.incrementViewCount(first.getId());

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[2].trialId").value(first.getId()))
                .andExpect(jsonPath("$.data.content[2].authorNickname").value("목**"))
                .andExpect(jsonPath("$.data.content[2].viewCount").value(2))
                .andExpect(jsonPath("$.data.content[0].viewCount").value(0));
    }

    @Test
    void 작성자를_찾을_수_없으면_탈퇴한_회원으로_내려간다() throws Exception {
        trialRepository.save(new Trial(999_999L, category, "주인 없는 재판", "본문은 열 글자 이상입니다."));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value("주인 없는 재판"))
                .andExpect(jsonPath("$.data.content[0].authorNickname").value("탈퇴한 회원"));
    }

    @Test
    void 본문은_앞부분만_미리보기로_내려간다() throws Exception {
        trialRepository.save(new Trial(meId, category, "긴 본문 재판", "가".repeat(150)));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].contentPreview").value("가".repeat(100) + "..."));
    }

    @Test
    void 페이지_크기만큼만_내려주고_다음_페이지가_있음을_알린다() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString())
                        .param("sort", "latest").param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.size").value(2));

        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString())
                        .param("sort", "latest").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 정렬_기준이_잘못되면_INVALID_SORT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("sort", "random"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_SORT"));
    }

    @Test
    void categoryId가_없으면_INVALID_INPUT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void size가_범위를_벗어나면_INVALID_INPUT() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", category.getId().toString()).param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 없는_카테고리면_404_CATEGORY_NOT_FOUND() throws Exception {
        mockMvc.perform(get("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).param("categoryId", "9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    private Trial saveTrial(String title) {
        return trialRepository.save(new Trial(meId, category, title, "본문은 열 글자 이상입니다."));
    }

    private void vote(Trial trial, long voterId, long optionId) {
        voteRepository.save(new Vote(trial.getId(), voterId, optionId));
    }
}
