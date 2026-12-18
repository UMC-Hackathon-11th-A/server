package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.OpinionRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.time.LocalDateTime;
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
class OpinionUpdateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TrialRepository trialRepository;

    @Autowired
    private OpinionRepository opinionRepository;

    private TestMember me;
    private Opinion mine;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "opin02", "수정러");
        Category category = categoryRepository.findAll().get(0);
        Trial trial = trialRepository.save(new Trial(me.memberId(), category, "짜장 vs 짬뽕", "본문은 열 글자 이상입니다."));
        mine = opinionRepository.save(new Opinion(trial.getId(), me.memberId(), "처음 의견"));
    }

    @Test
    void 내_의견을_수정하면_200과_수정_시각이_담긴다() throws Exception {
        update(mine.getId(), "{\"body\":\"  고친 의견  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("의견이 수정되었습니다."))
                .andExpect(jsonPath("$.data.opinionId").value(mine.getId()))
                .andExpect(jsonPath("$.data.body").value("고친 의견"))
                .andExpect(jsonPath("$.data.editedAt").isNotEmpty());

        Opinion saved = opinionRepository.findById(mine.getId()).orElseThrow();
        assertThat(saved.getBody()).isEqualTo("고친 의견");
        assertThat(saved.getEditedAt()).isNotNull();
    }

    @Test
    void 의견은_1자와_300자까지_수정할_수_있다() throws Exception {
        update(mine.getId(), "{\"body\":\"가\"}").andExpect(status().isOk());
        update(mine.getId(), "{\"body\":\"" + "가".repeat(300) + "\"}").andExpect(status().isOk());
    }

    @Test
    void 본문이_비었거나_공백뿐이거나_300자를_넘으면_INVALID_INPUT() throws Exception {
        for (String json : new String[] {
                "{\"body\":\"\"}", "{\"body\":\"   \"}", "{}", "{\"body\":\"" + "가".repeat(301) + "\"}"}) {
            update(mine.getId(), json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        assertThat(opinionRepository.findById(mine.getId()).orElseThrow().getBody()).isEqualTo("처음 의견");
    }

    @Test
    void 남의_의견이면_403_FORBIDDEN() throws Exception {
        Opinion others = opinionRepository.save(new Opinion(mine.getTrialId(), me.memberId() + 1000, "남의 의견"));

        update(others.getId(), "{\"body\":\"가로채기\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("본인이 쓴 의견만 수정할 수 있습니다."));
        assertThat(opinionRepository.findById(others.getId()).orElseThrow().getBody()).isEqualTo("남의 의견");
    }

    @Test
    void 없는_의견이면_404_OPINION_NOT_FOUND() throws Exception {
        update(999999L, "{\"body\":\"의견\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
    }

    @Test
    void 삭제된_의견이면_404_OPINION_NOT_FOUND() throws Exception {
        mine.delete(LocalDateTime.now());
        opinionRepository.save(mine);

        update(mine.getId(), "{\"body\":\"의견\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(patch("/api/opinions/" + mine.getId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"의견\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private ResultActions update(Long opinionId, String json) throws Exception {
        return mockMvc.perform(patch("/api/opinions/" + opinionId)
                .header(HttpHeaders.AUTHORIZATION, me.authorization())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
