package com.umc.dopamine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialRepository;
import com.umc.dopamine.repository.VoteRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.time.LocalDateTime;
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
class MemberVotedTrialControllerTest {

    private static final String PATH = "/api/members/me/votes";

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private VoteRepository voteRepository;

    @Test
    void 내_투표만_투표한_시각_최신순으로_페이지에_나온다() throws Exception {
        TestMember viewer = TestLogin.signUpAndLogin(mockMvc, "myvote01", "내투표회원");
        TestMember other = TestLogin.signUpAndLogin(mockMvc, "myvote02", "다른투표회원");
        Category category = categoryRepository.findAll().getFirst();
        Trial firstWritten = trialRepository.save(new Trial(other.memberId(), category, "먼저 쓴 글", "투표 목록 테스트"));
        Trial laterWritten = trialRepository.save(new Trial(other.memberId(), category, "나중에 쓴 글", "투표 목록 테스트"));
        Trial onlyOther = trialRepository.save(new Trial(other.memberId(), category, "남의 투표", "투표 목록 테스트"));
        LocalDateTime now = LocalDateTime.now();
        voteRepository.save(new Vote(laterWritten.getId(), viewer.memberId(), 101L, now.minusDays(2)));
        voteRepository.save(new Vote(firstWritten.getId(), viewer.memberId(), 102L, now.minusDays(1)));
        voteRepository.save(new Vote(onlyOther.getId(), other.memberId(), 103L, now));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, viewer.authorization()).param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].trialId").value(firstWritten.getId()))
                .andExpect(jsonPath("$.data.content[0].voted").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, viewer.authorization())
                        .param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].trialId").value(laterWritten.getId()))
                .andExpect(jsonPath("$.data.hasNext").value(false));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, viewer.authorization()).param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(0));
    }

    @Test
    void 로그인_하지_않으면_조회할_수_없다() throws Exception {
        mockMvc.perform(get(PATH)).andExpect(status().isUnauthorized());
    }
}
