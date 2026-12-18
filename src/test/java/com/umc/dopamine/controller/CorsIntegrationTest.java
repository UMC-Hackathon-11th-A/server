package com.umc.dopamine.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * CORS_ALLOWED_ORIGINS 와 REFRESH_COOKIE_SAME_SITE=None 을 넣은 운영(크로스 사이트) 설정의 통합 테스트.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:cors_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "cors.allowed-origins=https://dopamine.example.app, https://preview.example.app",
        "auth.refresh-cookie.same-site=None"
})
@AutoConfigureMockMvc
class CorsIntegrationTest {

    private static final String ALLOWED = "https://dopamine.example.app";
    private static final String OTHER_ALLOWED = "https://preview.example.app";
    private static final String DENIED = "https://evil.example.com";
    private static final String PASSWORD = "dopa1234!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @BeforeEach
    void setUp() throws Exception {
        authSessionRepository.deleteAll();
        memberRepository.deleteAll();
        mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                        {"loginId":"dopa01","password":"%s","passwordConfirm":"%s","nickname":"도파민러"}"""
                        .formatted(PASSWORD, PASSWORD)))
                .andExpect(status().isCreated());
    }

    @Test
    void preflightFromAllowedOriginIsAccepted() throws Exception {
        preflight("/api/auth/login", "POST", ALLOWED, "Content-Type")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("POST")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, containsString("DELETE")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600"));
        preflight("/api/auth/login", "POST", OTHER_ALLOWED, "Content-Type")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, OTHER_ALLOWED));
    }

    @Test
    void preflightForProtectedApiPassesWithoutToken() throws Exception {
        preflight("/api/members/me", "DELETE", ALLOWED, "Authorization, Content-Type")
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Authorization")))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, containsString("Content-Type")));
    }

    @Test
    void preflightFromDeniedOriginIsRejected() throws Exception {
        preflight("/api/auth/login", "POST", DENIED, "Content-Type")
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void preflightWithUnlistedHeaderIsRejected() throws Exception {
        preflight("/api/auth/login", "POST", ALLOWED, "X-Custom-Header")
                .andExpect(status().isForbidden());
    }

    @Test
    void actualRequestFromDeniedOriginIsRejected() throws Exception {
        mockMvc.perform(get("/api/health").header(HttpHeaders.ORIGIN, DENIED))
                .andExpect(status().isForbidden());
    }

    @Test
    void unauthorizedResponseStillCarriesCorsHeaders() throws Exception {
        // 프론트가 401 을 읽어야 재발급을 시도할 수 있다.
        mockMvc.perform(delete("/api/members/me").header(HttpHeaders.ORIGIN, ALLOWED))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void sameOriginRequestWithoutOriginHeaderWorksAsBefore() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void loginFromAllowedOriginSetsSameSiteNoneSecureCookie() throws Exception {
        mockMvc.perform(post("/api/auth/login").header(HttpHeaders.ORIGIN, ALLOWED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"dopa01\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=None")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth/refresh")));
    }

    private ResultActions preflight(String path, String method, String origin, String headers) throws Exception {
        return mockMvc.perform(options(path)
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, headers));
    }
}
