package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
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
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 토큰 재발급 API 통합 테스트 (MockMvc + H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
class RefreshApiIntegrationTest {

    private static final String PASSWORD = "dopa1234!";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Pattern COOKIE_VALUE = Pattern.compile("refreshToken=([^;]*)");
    private static final Pattern MAX_AGE = Pattern.compile("Max-Age=(\\d+)");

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
    void refreshIssuesNewAccessTokenAndRotatesCookie() throws Exception {
        Tokens login = login();
        LocalDateTime expiresAtBefore = sessionExpiresAt();

        MvcResult result = refresh(login.refreshToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("요청이 성공했습니다."))
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.memberId").doesNotExist())
                .andExpect(jsonPath("$.data.nickname").doesNotExist())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth/refresh")))
                .andReturn();

        Tokens refreshed = tokensOf(result);
        assertThat(refreshed.refreshToken()).isNotBlank().isNotEqualTo(login.refreshToken());
        // 쿠키 수명은 세션 만료까지 남은 시간 이하이고, 세션 만료 시각은 늘어나지 않는다.
        assertThat(maxAgeOf(result)).isPositive().isLessThanOrEqualTo(604800);
        assertThat(sessionExpiresAt()).isEqualTo(expiresAtBefore);
        // 같은 세션(sid)을 그대로 쓴다.
        assertThat(sessionIdOf(refreshed.accessToken())).isEqualTo(sessionIdOf(login.accessToken()));
        assertThat(authSessionRepository.count()).isEqualTo(1);

        // 새 액세스 토큰으로 보호 API(로그아웃)를 호출할 수 있다.
        mockMvc.perform(post("/api/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshed.accessToken()))
                .andExpect(status().isOk());
    }

    @Test
    void oldRefreshTokenCannotBeReused() throws Exception {
        Tokens login = login();
        Tokens refreshed = tokensOf(refresh(login.refreshToken()).andExpect(status().isOk()).andReturn());

        expectRejected(refresh(login.refreshToken()));
        // 새 토큰은 계속 쓸 수 있다.
        refresh(refreshed.refreshToken()).andExpect(status().isOk());
    }

    @Test
    void refreshAfterLogoutIsRejected() throws Exception {
        Tokens login = login();
        mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + login.accessToken()))
                .andExpect(status().isOk());

        expectRejected(refresh(login.refreshToken()));
    }

    @Test
    void expiredSessionIsRejected() throws Exception {
        Tokens login = login();
        jdbcTemplate.update("UPDATE auth_sessions SET expires_at = ?", LocalDateTime.now(SEOUL).minusSeconds(1));

        expectRejected(refresh(login.refreshToken()));
    }

    @Test
    void missingOrEmptyCookieIsRejected() throws Exception {
        expectRejected(mockMvc.perform(post("/api/auth/refresh")));
        expectRejected(refresh(""));
        expectRejected(refresh("not-a-real-token"));
    }

    @Test
    void deletedMemberIsRejected() throws Exception {
        Tokens login = login();
        jdbcTemplate.update("UPDATE members SET deleted_at = ? WHERE login_id = ?",
                LocalDateTime.now(SEOUL), "dopa01");

        expectRejected(refresh(login.refreshToken()));
    }

    @Test
    void sessionsOnTwoDevicesAreIndependent() throws Exception {
        Tokens firstDevice = login();
        Tokens secondDevice = login();

        refresh(firstDevice.refreshToken()).andExpect(status().isOk());

        // 기기1 재발급은 기기2 토큰에 영향이 없다.
        refresh(secondDevice.refreshToken()).andExpect(status().isOk());
        assertThat(authSessionRepository.count()).isEqualTo(2);
    }

    @Test
    void expiredAccessTokenDoesNotBlockRefresh() throws Exception {
        Tokens login = login();
        String expiredAccessToken = Jwts.builder()
                .subject("1")
                .claim(JwtTokenProvider.SESSION_ID_CLAIM, sessionIdOf(login.accessToken()))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();

        mockMvc.perform(post("/api/auth/refresh")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredAccessToken)
                        .cookie(new Cookie("refreshToken", login.refreshToken())))
                .andExpect(status().isOk());
    }

    private Tokens login() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"dopa01\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        return tokensOf(result);
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", refreshToken)));
    }

    private void expectRejected(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("다시 로그인해 주세요."))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    private Tokens tokensOf(MvcResult result) throws Exception {
        String accessToken = JsonPath.read(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.accessToken");
        Matcher matcher = COOKIE_VALUE.matcher(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));
        assertThat(matcher.find()).isTrue();
        return new Tokens(accessToken, matcher.group(1));
    }

    private long maxAgeOf(MvcResult result) {
        Matcher matcher = MAX_AGE.matcher(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));
        assertThat(matcher.find()).isTrue();
        return Long.parseLong(matcher.group(1));
    }

    private LocalDateTime sessionExpiresAt() {
        return jdbcTemplate.queryForObject("SELECT expires_at FROM auth_sessions", LocalDateTime.class);
    }

    private String sessionIdOf(String accessToken) {
        return Jwts.parser().verifyWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8))).build()
                .parseSignedClaims(accessToken).getPayload()
                .get(JwtTokenProvider.SESSION_ID_CLAIM, String.class);
    }

    private record Tokens(String accessToken, String refreshToken) {
    }
}
