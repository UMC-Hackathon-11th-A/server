package com.umc.dopamine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.repository.CategoryRepository;
import com.umc.dopamine.repository.TrialRepository;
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
class CategoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private TrialRepository trialRepository;

    private TestMember me;

    @BeforeEach
    void setUp() throws Exception {
        me = TestLogin.signUpAndLogin(mockMvc, "cate01", "카테고리러");
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 카테고리_5개가_순서대로_조회된다() throws Exception {
        mockMvc.perform(get("/api/categories").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.length()").value(5))
                .andExpect(jsonPath("$.data[0].name").value("자유"))
                .andExpect(jsonPath("$.data[0].description").value("아무 주제나 자유롭게"))
                .andExpect(jsonPath("$.data[4].name").value("정치/시사"))
                .andExpect(jsonPath("$.data[0].activeTrialCount").value(0));
    }

    @Test
    void 카테고리별_재판_수가_집계된다() throws Exception {
        Category free = categoryRepository.findAll().stream().filter(c -> c.getName().equals("자유")).findFirst().orElseThrow();
        trialRepository.save(new Trial(me.memberId(), free, "짜장 vs 짬뽕", "본문은 열 글자 이상입니다."));
        trialRepository.save(new Trial(me.memberId(), free, "탕수육 부먹 찍먹", "본문은 열 글자 이상입니다."));

        mockMvc.perform(get("/api/categories").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].activeTrialCount").value(2))
                .andExpect(jsonPath("$.data[1].activeTrialCount").value(0));
    }
}
