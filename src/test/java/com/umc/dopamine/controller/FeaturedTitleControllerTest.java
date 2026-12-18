package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:featured_title_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class FeaturedTitleControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Test
    void selectsOnlyEarnedTitlesAndReplacesPreviousSelection() throws Exception {
        TestMember me = TestLogin.signUpAndLogin(mvc, "profile2", "칭호회원");
        jdbc.update("INSERT INTO titles (title_id, name, condition_text) VALUES (901, '첫 재판', '조건')");
        jdbc.update("INSERT INTO titles (title_id, name, condition_text) VALUES (902, '두 번째', '조건')");
        jdbc.update("INSERT INTO titles (title_id, name, condition_text) VALUES (903, '미획득', '조건')");
        jdbc.update("INSERT INTO member_titles (member_id, title_id, earned_at) VALUES (?, 901, CURRENT_TIMESTAMP)", me.memberId());
        jdbc.update("INSERT INTO member_titles (member_id, title_id, earned_at) VALUES (?, 902, CURRENT_TIMESTAMP)", me.memberId());
        select(me, "{}").andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        select(me, "{\"titleId\":999999}").andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("TITLE_NOT_FOUND"));
        select(me, "{\"titleId\":903}").andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("TITLE_NOT_EARNED"));
        select(me, "{\"titleId\":901}").andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("첫 재판"));
        select(me, "{\"titleId\":902}").andExpect(status().isOk()).andExpect(jsonPath("$.data.titleId").value(902));
        assertThat(jdbc.queryForObject("SELECT title_id FROM featured_titles WHERE member_id = ?", Long.class, me.memberId())).isEqualTo(902L);
        mvc.perform(put("/api/members/me/featured-title").contentType(MediaType.APPLICATION_JSON).content("{\"titleId\":901}"))
                .andExpect(status().isUnauthorized());
    }
    private org.springframework.test.web.servlet.ResultActions select(TestMember member, String body) throws Exception {
        return mvc.perform(put("/api/members/me/featured-title").header(HttpHeaders.AUTHORIZATION, member.authorization())
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
