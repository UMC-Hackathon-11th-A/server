package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/** @author 최준혁 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ShortFeedControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private VoteRepository voteRepository;

    private TestMember viewer;
    private Category category;

    @BeforeEach
    void setUp() throws Exception {
        viewer = TestLogin.signUpAndLogin(mockMvc, "short01", "숏폼회원");
        category = categoryRepository.findAll().stream()
                .filter(item -> item.getName().equals("자유"))
                .findFirst().orElseThrow();
    }

    @Test
    void 미투표_재판_두_장을_먼저_보여주고_투표한_재판을_같은_페이지에_이어서_보여준다() throws Exception {
        Trial voted = saveTrial("투표 완료");
        Trial popular = saveTrial("인기 재판");
        Trial newest = saveTrial("최신 재판");
        voteRepository.save(new Vote(voted.getId(), viewer.memberId(), 101L));
        voteRepository.save(new Vote(voted.getId(), 901L, 102L));
        voteRepository.save(new Vote(voted.getId(), 902L, 101L));
        voteRepository.save(new Vote(popular.getId(), 901L, 101L));

        String response = getPage(null);

        assertThat(trialIds(response)).containsExactly(popular.getId(), newest.getId(), voted.getId());
        assertThat(JsonPath.<List<Boolean>>read(response, "$.data.content[*].voted"))
                .containsExactly(false, false, true);
        assertThat(cursor(response)).isNull();
    }

    @Test
    void 다음_페이지에서_남은_미투표_재판을_먼저_읽고_투표한_재판까지_이어서_반환한다() throws Exception {
        List<Long> unvotedIds = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            unvotedIds.add(saveTrial("미투표 카드 " + index).getId());
        }

        List<Long> votedIds = new ArrayList<>();
        for (int index = 0; index < 11; index++) {
            Trial trial = saveTrial("투표 완료 카드 " + index);
            voteRepository.save(new Vote(trial.getId(), viewer.memberId(), 101L));
            votedIds.add(trial.getId());
        }

        String first = getPage(null);
        assertThat(trialIds(first)).containsExactlyElementsOf(unvotedIds.reversed().subList(0, 10));
        assertThat(cursor(first)).isNotNull();

        String second = getPage(cursor(first));
        List<Long> expectedSecond = new ArrayList<>(unvotedIds.reversed().subList(10, 12));
        expectedSecond.addAll(votedIds.reversed().subList(0, 8));
        assertThat(trialIds(second)).containsExactlyElementsOf(expectedSecond);
        assertThat(JsonPath.<List<Boolean>>read(second, "$.data.content[*].voted"))
                .containsExactly(false, false, true, true, true, true, true, true, true, true);
        assertThat(cursor(second)).isNotNull();

        String third = getPage(cursor(second));
        assertThat(trialIds(third)).containsExactlyElementsOf(votedIds.reversed().subList(8, 11));
        assertThat(cursor(third)).isNull();
    }

    @Test
    void 다음_페이지를_받기_전에_투표한_재판을_건너뛰고_끝까지_중복_없이_반환한다() throws Exception {
        List<Trial> trials = new ArrayList<>();
        for (int index = 0; index < 27; index++) {
            trials.add(saveTrial("연속 카드 " + index));
        }
        String first = getPage(null);
        List<Long> firstIds = trialIds(first);
        assertThat(firstIds).hasSize(10);
        assertThat(cursor(first)).isNotNull();
        Long newlyVoted = trials.get(15).getId();
        assertThat(firstIds).doesNotContain(newlyVoted);
        voteRepository.save(new Vote(newlyVoted, viewer.memberId(), 101L));

        String second = getPage(cursor(first));
        String third = getPage(cursor(second));
        List<Long> allIds = new ArrayList<>(firstIds);
        allIds.addAll(trialIds(second));
        allIds.addAll(trialIds(third));

        assertThat(trialIds(second)).hasSize(10);
        assertThat(trialIds(third)).hasSize(6);
        assertThat(allIds).doesNotHaveDuplicates()
                .containsExactlyElementsOf(trials.reversed().stream().map(Trial::getId)
                        .filter(id -> !id.equals(newlyVoted)).toList());
        assertThat(cursor(third)).isNull();
    }

    @Test
    void 다른_회원의_커서는_사용할_수_없다() throws Exception {
        for (int index = 0; index < 11; index++) saveTrial("다른 회원 커서 " + index);
        String cursor = cursor(getPage(null));
        assertThat(cursor).isNotNull();
        TestMember other = TestLogin.signUpAndLogin(mockMvc, "short02", "다른회원");

        mockMvc.perform(get("/api/feeds/shorts").header(HttpHeaders.AUTHORIZATION, other.authorization())
                        .param("cursor", cursor))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURSOR"));
    }

    @Test
    void 모든_재판에_투표하면_투표한_재판을_계속_넘길_수_있다() throws Exception {
        List<Long> votedIds = new ArrayList<>();
        for (int index = 0; index < 12; index++) {
            Trial trial = saveTrial("다시 보는 재판 " + index);
            voteRepository.save(new Vote(trial.getId(), viewer.memberId(), 101L));
            votedIds.add(trial.getId());
        }

        String first = getPage(null);
        assertThat(trialIds(first)).hasSize(10);
        assertThat(cursor(first)).isNotNull();
        assertThat(JsonPath.<List<Boolean>>read(first, "$.data.content[*].voted")).containsOnly(true);
        String second = getPage(cursor(first));
        assertThat(trialIds(second)).hasSize(2);
        assertThat(JsonPath.<List<Boolean>>read(second, "$.data.content[*].voted")).containsOnly(true);
        List<Long> shown = new ArrayList<>(trialIds(first));
        shown.addAll(trialIds(second));
        assertThat(shown).containsExactlyInAnyOrderElementsOf(votedIds);
        assertThat(cursor(second)).isNull();

        Trial unvoted = saveTrial("새 미투표 재판");
        String reopened = getPage(null);
        assertThat(trialIds(reopened).getFirst()).isEqualTo(unvoted.getId());
        assertThat(JsonPath.<List<Boolean>>read(reopened, "$.data.content[*].voted"))
                .containsExactly(false, true, true, true, true, true, true, true, true, true);
        assertThat(cursor(reopened)).isNotNull();
    }

    @Test
    void 후보_재판이_한_건도_없으면_빈_목록을_반환한다() throws Exception {
        String response = getPage(null);
        assertThat(trialIds(response)).isEmpty();
        assertThat(cursor(response)).isNull();
    }

    private Trial saveTrial(String title) {
        return trialRepository.save(new Trial(viewer.memberId(), category, title, "숏폼 조회 테스트 본문"));
    }

    private String getPage(String cursor) throws Exception {
        var request = get("/api/feeds/shorts").header(HttpHeaders.AUTHORIZATION, viewer.authorization())
                .param("categoryId", category.getId().toString());
        if (cursor != null) request.param("cursor", cursor);
        return mockMvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private static List<Long> trialIds(String response) {
        List<Number> ids = JsonPath.read(response, "$.data.content[*].trialId");
        return ids.stream().map(Number::longValue).toList();
    }

    private static String cursor(String response) {
        return JsonPath.read(response, "$.data.nextCursor");
    }
}
