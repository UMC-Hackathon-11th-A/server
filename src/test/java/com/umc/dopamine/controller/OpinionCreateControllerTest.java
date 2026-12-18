package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OpinionCreateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TrialRepository trialRepository;

    @Autowired
    private TrialOptionRepository trialOptionRepository;

    @Autowired
    private VoteRepository voteRepository;

    @Autowired
    private OpinionRepository opinionRepository;

    private TestMember me;
    private Trial trial;
    private TrialOption agree;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "opin01", "의견러");
        Category category = categoryRepository.findAll().get(0);
        trial = trialRepository.save(new Trial(me.memberId(), category, "짜장 vs 짬뽕", "본문은 열 글자 이상입니다."));
        trialOptionRepository.save(new TrialOption(trial, "반대", 1));
        agree = trialOptionRepository.save(new TrialOption(trial, "찬성", 2));
    }

    @Test
    void 투표한_회원이_의견을_쓰면_201과_내가_고른_선택지가_담긴다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));

        create(trial.getId(), "{\"body\":\"  저라면 헤어집니다  \"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("CREATED"))
                .andExpect(jsonPath("$.message").value("의견이 등록되었습니다."))
                .andExpect(jsonPath("$.data.opinionId").isNumber())
                .andExpect(jsonPath("$.data.trialId").value(trial.getId()))
                .andExpect(jsonPath("$.data.parentOpinionId").value(nullValue()))
                .andExpect(jsonPath("$.data.optionId").value(agree.getId()))
                .andExpect(jsonPath("$.data.optionLabel").value("찬성"))
                .andExpect(jsonPath("$.data.body").value("저라면 헤어집니다"))
                .andExpect(jsonPath("$.data.likeCount").value(0))
                .andExpect(jsonPath("$.data.createdAt").isNotEmpty());

        assertThat(opinionRepository.findAll()).hasSize(1);
        assertThat(opinionRepository.findAll().get(0).getAuthorId()).isEqualTo(me.memberId());
    }

    @Test
    void 같은_재판에_의견을_여러_번_쓸_수_있다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));

        create(trial.getId(), "{\"body\":\"첫 의견\"}").andExpect(status().isCreated());
        create(trial.getId(), "{\"body\":\"두 번째 의견\"}").andExpect(status().isCreated());

        assertThat(opinionRepository.count()).isEqualTo(2);
    }

    @Test
    void 의견은_1자와_300자까지_쓸_수_있다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));

        create(trial.getId(), "{\"body\":\"가\"}").andExpect(status().isCreated());
        create(trial.getId(), "{\"body\":\"" + "가".repeat(300) + "\"}").andExpect(status().isCreated());
    }

    @Test
    void 본문이_비었거나_공백뿐이거나_300자를_넘으면_INVALID_INPUT() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));

        for (String json : new String[] {
                "{\"body\":\"\"}", "{\"body\":\"   \"}", "{}", "{\"body\":\"" + "가".repeat(301) + "\"}"}) {
            create(trial.getId(), json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.message").value("의견을 1~300자로 입력해 주세요."));
        }
    }

    @Test
    void 원댓글에_답글을_달면_parentOpinionId가_담긴다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));
        Opinion root = opinionRepository.save(new Opinion(trial.getId(), me.memberId(), "원댓글"));

        create(trial.getId(), "{\"body\":\"답글입니다\",\"parentOpinionId\":" + root.getId() + "}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.parentOpinionId").value(root.getId()))
                .andExpect(jsonPath("$.data.optionLabel").value("찬성"));

        Opinion reply = opinionRepository.findAll().stream()
                .filter(opinion -> opinion.getBody().equals("답글입니다")).findFirst().orElseThrow();
        assertThat(reply.getParentOpinionId()).isEqualTo(root.getId());
    }

    @Test
    void 답글에는_답글을_달_수_없다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));
        Opinion root = opinionRepository.save(new Opinion(trial.getId(), me.memberId(), "원댓글"));
        Opinion reply = opinionRepository.save(new Opinion(trial.getId(), me.memberId(), root.getId(), "답글", null));

        create(trial.getId(), "{\"body\":\"답글의 답글\",\"parentOpinionId\":" + reply.getId() + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("부모 의견은 같은 재판의 원댓글이어야 합니다."));
    }

    @Test
    void 다른_재판의_의견에는_답글을_달_수_없다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));
        Trial other = trialRepository.save(
                new Trial(me.memberId(), trial.getCategory(), "다른 재판", "본문은 열 글자 이상입니다."));
        Opinion otherRoot = opinionRepository.save(new Opinion(other.getId(), me.memberId(), "다른 재판 의견"));

        create(trial.getId(), "{\"body\":\"답글\",\"parentOpinionId\":" + otherRoot.getId() + "}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 없거나_삭제된_부모_의견이면_404_OPINION_NOT_FOUND() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId(), agree.getId()));
        Opinion deleted = opinionRepository.save(new Opinion(trial.getId(), me.memberId(), "삭제될 원댓글"));
        deleted.delete(LocalDateTime.now());

        create(trial.getId(), "{\"body\":\"답글\",\"parentOpinionId\":999999}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
        create(trial.getId(), "{\"body\":\"답글\",\"parentOpinionId\":" + deleted.getId() + "}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
    }

    @Test
    void 투표하지_않았으면_403_VOTE_REQUIRED() throws Exception {
        create(trial.getId(), "{\"body\":\"의견\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VOTE_REQUIRED"));
    }

    @Test
    void 다른_회원의_투표로는_쓸_수_없다() throws Exception {
        voteRepository.save(new Vote(trial.getId(), me.memberId() + 1000, agree.getId()));

        create(trial.getId(), "{\"body\":\"의견\"}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VOTE_REQUIRED"));
    }

    @Test
    void 없는_재판이면_404_TRIAL_NOT_FOUND() throws Exception {
        create(999999L, "{\"body\":\"의견\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TRIAL_NOT_FOUND"));
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(post("/api/trials/" + trial.getId() + "/opinions")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"body\":\"의견\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private ResultActions create(Long trialId, String json) throws Exception {
        return mockMvc.perform(post("/api/trials/" + trialId + "/opinions")
                .header(HttpHeaders.AUTHORIZATION, me.authorization())
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
