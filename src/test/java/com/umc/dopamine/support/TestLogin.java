package com.umc.dopamine.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** 로그인이 필요한 API를 테스트할 때 실제 회원가입·로그인 API로 토큰을 받아 오는 도우미 */
public final class TestLogin {

    private static final String PASSWORD = "dopa1234!";

    private TestLogin() {
    }

    /** 가입과 로그인을 마친 테스트 회원 */
    public record TestMember(Long memberId, String authorization) {
    }

    /** 아이디(8자 이하)와 닉네임(10자 이하)으로 가입하고 로그인한 회원을 돌려준다. */
    public static TestMember signUpAndLogin(MockMvc mockMvc, String loginId, String nickname) throws Exception {
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                        {"loginId":"%s","password":"%s","passwordConfirm":"%s","nickname":"%s"}"""
                        .formatted(loginId, PASSWORD, PASSWORD, nickname)))
                .andExpect(status().isCreated());
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"%s\",\"password\":\"%s\"}".formatted(loginId, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        Number memberId = JsonPath.read(body, "$.data.memberId");
        String accessToken = JsonPath.read(body, "$.data.accessToken");
        return new TestMember(memberId.longValue(), "Bearer " + accessToken);
    }
}
