package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.TrialOption;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialOptionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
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

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class TrialCreateControllerTest {

    private static final String VALID_TITLE = "카톡 읽씹 3시간, 이별 사유 된다?";
    private static final String VALID_CONTENT = "사귄 지 200일 된 애인이 제 카톡을 3시간째 읽고 답이 없어요.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrialRepository trialRepository;

    @Autowired
    private TrialOptionRepository trialOptionRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    private TestMember me;
    private long categoryId;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "write01", "글쓴이");
        categoryId = categoryRepository.findAll().get(0).getId();
    }

    @Test
    void 재판을_작성하면_201과_재판_번호를_돌려주고_선택지가_순서대로_저장된다() throws Exception {
        long before = trialRepository.count();

        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\"" + VALID_TITLE + "\",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\" 헤어질 만한 사유다 \"},{\"label\":\"아직은 아니다\"}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("CREATED"))
                .andExpect(jsonPath("$.data.trialId").isNumber());

        assertThat(trialRepository.count()).isEqualTo(before + 1);
        List<TrialOption> options = trialOptionRepository.findAll();
        assertThat(options).extracting(TrialOption::getLabel).containsExactly("헤어질 만한 사유다", "아직은 아니다");
        assertThat(options).extracting(TrialOption::getDisplayOrder).containsExactly(1, 2);
    }

    @Test
    void 제목_2자와_본문_1자를_앞뒤_공백을_제외하고_저장한다() throws Exception {
        requestCreate("""
                {
                  "categoryId": %d,
                  "title": " 질문 ",
                  "body": " 응 ",
                  "options": [{"label": "A"}, {"label": "B"}]
                }
                """.formatted(categoryId))
                .andExpect(status().isCreated());

        assertThat(trialRepository.findAll()).singleElement().satisfies(trial -> {
            assertThat(trial.getTitle()).isEqualTo("질문");
            assertThat(trial.getBody()).isEqualTo("응");
        });
    }

    @Test
    void 제목이_2자_미만이면_INVALID_INPUT() throws Exception {
        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\" 짧 \",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\"A\"},{\"label\":\"B\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 본문이_비어_있으면_INVALID_INPUT() throws Exception {
        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\"" + VALID_TITLE + "\",\"body\":\"   \","
                + "\"options\":[{\"label\":\"A\"},{\"label\":\"B\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 선택지가_1개면_TRIAL_OPTIONS_INVALID() throws Exception {
        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\"" + VALID_TITLE + "\",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\"A\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRIAL_OPTIONS_INVALID"));
    }

    @Test
    void 선택지가_3개면_TRIAL_OPTIONS_INVALID이고_재판을_저장하지_않는다() throws Exception {
        long before = trialRepository.count();

        requestCreate("""
                {
                  "categoryId": %d,
                  "title": "%s",
                  "body": "%s",
                  "options": [{"label": "A"}, {"label": "B"}, {"label": "C"}]
                }
                """.formatted(categoryId, VALID_TITLE, VALID_CONTENT))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRIAL_OPTIONS_INVALID"));

        assertThat(trialRepository.count()).isEqualTo(before);
    }

    @Test
    void 선택지_이름이_겹치면_TRIAL_OPTIONS_INVALID() throws Exception {
        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\"" + VALID_TITLE + "\",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\"A\"},{\"label\":\" A \"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRIAL_OPTIONS_INVALID"));
    }

    @Test
    void 선택지_이름이_80자를_넘으면_TRIAL_OPTIONS_INVALID() throws Exception {
        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\"" + VALID_TITLE + "\",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\"" + "가".repeat(81) + "\"},{\"label\":\"B\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TRIAL_OPTIONS_INVALID"));
    }

    @Test
    void 없는_카테고리면_404_CATEGORY_NOT_FOUND() throws Exception {
        requestCreate("{\"categoryId\":9999,\"title\":\"" + VALID_TITLE + "\",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\"A\"},{\"label\":\"B\"}]}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void 요청_본문이_JSON이_아니면_INVALID_INPUT() throws Exception {
        requestCreate("not-json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(post("/api/trials").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 작성자는_토큰의_회원으로_저장된다() throws Exception {
        requestCreate("{\"categoryId\":" + categoryId + ",\"title\":\"" + VALID_TITLE + "\",\"body\":\"" + VALID_CONTENT + "\","
                + "\"options\":[{\"label\":\"A\"},{\"label\":\"B\"}]}")
                .andExpect(status().isCreated());

        assertThat(trialRepository.findAll()).extracting(t -> t.getAuthorId()).containsExactly(me.memberId());
    }

    private ResultActions requestCreate(String json) throws Exception {
        return mockMvc.perform(post("/api/trials").header(HttpHeaders.AUTHORIZATION, me.authorization()).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
