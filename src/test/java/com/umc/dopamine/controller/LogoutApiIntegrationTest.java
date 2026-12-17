package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.umc.dopamine.global.security.JwtTokenProvider;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 로그아웃 API 와 공통 인증(액세스 토큰 검증) 통합 테스트 (MockMvc + H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
class LogoutApiIntegrationTest {

    private static final String PASSWORD = "dopa1234!";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${jwt.secret}")
    private String jwtSecret;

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
    void logoutRevokesSessionAndDeletesCookie() throws Exception {
        String accessToken = loginAndGetAccessToken();

        logout("Bearer " + accessToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("로그아웃되었습니다."))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refreshToken=;")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth/refresh")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")));

        LocalDateTime revokedAt = jdbcTemplate.queryForObject(
                "SELECT revoked_at FROM auth_sessions WHERE session_id = ?", LocalDateTime.class,
                sessionIdOf(accessToken));
        assertThat(revokedAt).isNotNull();
    }

    @Test
    void sameAccessTokenIsRejectedAfterLogout() throws Exception {
        String accessToken = loginAndGetAccessToken();
        logout("Bearer " + accessToken).andExpect(status().isOk());

        expectUnauthorized(logout("Bearer " + accessToken));
    }

    @Test
    void otherDeviceSessionStaysValidAfterLogout() throws Exception {
        String firstDevice = loginAndGetAccessToken();
        String secondDevice = loginAndGetAccessToken();

        logout("Bearer " + firstDevice).andExpect(status().isOk());

        Integer activeSessions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth_sessions WHERE revoked_at IS NULL", Integer.class);
        assertThat(activeSessions).isEqualTo(1);
        logout("Bearer " + secondDevice).andExpect(status().isOk());
    }

    @Test
    void missingOrMalformedTokenIsUnauthorized() throws Exception {
        expectUnauthorized(mockMvc.perform(post("/api/auth/logout")));
        expectUnauthorized(logout("Bearer "));
        expectUnauthorized(logout("Bearer not-a-jwt"));
        expectUnauthorized(logout(loginAndGetAccessToken())); // Bearer 접두어 없음
    }

    @Test
    void forgedTokenIsUnauthorized() throws Exception {
        String accessToken = loginAndGetAccessToken();
        SecretKey otherKey = Keys.hmacShaKeyFor(
                "another-secret-key-for-forged-tokens-32b!".getBytes(StandardCharsets.UTF_8));

        expectUnauthorized(logout("Bearer " + token(memberIdOf(accessToken), sessionIdOf(accessToken),
                Instant.now().plusSeconds(600), otherKey)));
    }

    @Test
    void expiredTokenIsUnauthorized() throws Exception {
        String accessToken = loginAndGetAccessToken();

        expectUnauthorized(logout("Bearer " + token(memberIdOf(accessToken), sessionIdOf(accessToken),
                Instant.now().minusSeconds(1), signingKey())));
    }

    @Test
    void unknownSessionIsUnauthorized() throws Exception {
        String accessToken = loginAndGetAccessToken();

        expectUnauthorized(logout("Bearer " + token(memberIdOf(accessToken), UUID.randomUUID().toString(),
                Instant.now().plusSeconds(600), signingKey())));
    }

    @Test
    void deletedMemberIsUnauthorized() throws Exception {
        String accessToken = loginAndGetAccessToken();
        jdbcTemplate.update("UPDATE members SET deleted_at = ? WHERE login_id = ?",
                LocalDateTime.now(SEOUL), "dopa01");

        expectUnauthorized(logout("Bearer " + accessToken));
    }

    @Test
    void protectedPathsNeedTokenByDefault() throws Exception {
        expectUnauthorized(mockMvc.perform(get("/api/some-protected-api")));
    }

    @Test
    void publicApisWorkWithoutToken() throws Exception {
        mockMvc.perform(get("/api/members/availability").param("loginId", "zzzz01"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/health")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"dopa01\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void swaggerMarksOnlyProtectedApisWithBearerAuth() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/auth/logout'].post.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/auth/signup'].post.security").isEmpty())
                .andExpect(jsonPath("$.paths['/api/members/availability'].get.security").isEmpty())
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray());
    }

    private String loginAndGetAccessToken() throws Exception {
        String body = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"dopa01\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$.data.accessToken");
    }

    private ResultActions logout(String authorization) throws Exception {
        return mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, authorization));
    }

    private void expectUnauthorized(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    private SecretKey signingKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    private String token(String memberId, String sessionId, Instant expiresAt, SecretKey key) {
        return Jwts.builder()
                .subject(memberId)
                .claim(JwtTokenProvider.SESSION_ID_CLAIM, sessionId)
                .issuedAt(Date.from(expiresAt.minusSeconds(900)))
                .expiration(Date.from(expiresAt))
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    private String memberIdOf(String accessToken) {
        return Jwts.parser().verifyWith(signingKey()).build()
                .parseSignedClaims(accessToken).getPayload().getSubject();
    }

    private String sessionIdOf(String accessToken) {
        return Jwts.parser().verifyWith(signingKey()).build()
                .parseSignedClaims(accessToken).getPayload()
                .get(JwtTokenProvider.SESSION_ID_CLAIM, String.class);
    }
}
