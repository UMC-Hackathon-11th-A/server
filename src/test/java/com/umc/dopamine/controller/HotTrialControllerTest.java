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
class HotTrialControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private TrialRepository trialRepository;
    @Autowired private VoteRepository voteRepository;

    private TestMember me;
    private Category love;
    private Category free;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "hot01", "뜨거운러");
        love = findCategory("연애");
        free = findCategory("자유");
        Trial loveTrial = saveTrial(love, "연애 재판");
        Trial freeTrial = saveTrial(free, "자유 재판");
        voteRepository.save(new Vote(freeTrial.getId(), 10L, 101L));
        voteRepository.save(new Vote(freeTrial.getId(), 11L, 101L));
        voteRepository.save(new Vote(loveTrial.getId(), 12L, 201L));
    }

    @Test
    void categoryId가_없으면_전체_카테고리에서_인기순으로_고른다() throws Exception {
        mockMvc.perform(get("/api/feeds/hot").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].title").value("자유 재판"))
                .andExpect(jsonPath("$.data[1].title").value("연애 재판"))
                .andExpect(jsonPath("$.data[0].authorNickname").value("뜨***"));
    }

    @Test
    void categoryId를_보내면_그_카테고리의_재판만_고른다() throws Exception {
        mockMvc.perform(get("/api/feeds/hot").header(HttpHeaders.AUTHORIZATION, me.authorization())
                        .param("categoryId", love.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("연애 재판"))
                .andExpect(jsonPath("$.data[0].categoryId").value(love.getId()));
    }

    @Test
    void 없는_카테고리면_404_CATEGORY_NOT_FOUND() throws Exception {
        mockMvc.perform(get("/api/feeds/hot").header(HttpHeaders.AUTHORIZATION, me.authorization())
                        .param("categoryId", "9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CATEGORY_NOT_FOUND"));
    }

    private Category findCategory(String name) {
        return categoryRepository.findAll().stream()
                .filter(c -> c.getName().equals(name)).findFirst().orElseThrow();
    }

    private Trial saveTrial(Category category, String title) {
        return trialRepository.save(new Trial(me.memberId(), category, title, "본문은 열 글자 이상입니다."));
    }
}
