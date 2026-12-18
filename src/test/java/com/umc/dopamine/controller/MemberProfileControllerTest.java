package com.umc.dopamine.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.umc.dopamine.support.TestLogin;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:member_profile_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class MemberProfileControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Test
    void returnsProfileWithOrWithoutFeaturedTitle() throws Exception {
        var me = TestLogin.signUpAndLogin(mvc, "profile1", "프로필회원");
        mvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.memberId").value(me.memberId()))
                .andExpect(jsonPath("$.data.loginId").value("profile1"))
                .andExpect(jsonPath("$.data.nickname").value("프로필회원"))
                .andExpect(jsonPath("$.data.featuredTitle").value(nullValue()));
        jdbc.update("INSERT INTO titles (title_id, name, condition_text) VALUES (901, '첫 재판', '조건')");
        jdbc.update("INSERT INTO member_titles (member_id, title_id, earned_at) VALUES (?, 901, CURRENT_TIMESTAMP)", me.memberId());
        jdbc.update("INSERT INTO featured_titles (member_id, title_id) VALUES (?, 901)", me.memberId());
        mvc.perform(get("/api/members/me").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.featuredTitle.titleId").value(901))
                .andExpect(jsonPath("$.data.featuredTitle.name").value("첫 재판"));
        mvc.perform(get("/api/members/me")).andExpect(status().isUnauthorized());
    }
}
