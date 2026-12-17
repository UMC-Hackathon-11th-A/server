package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 회원 탈퇴 API 통합 테스트 (MockMvc + H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
class WithdrawApiIntegrationTest {

    private static final String PASSWORD = "dopa1234!";
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Pattern COOKIE_VALUE = Pattern.compile("refreshToken=([^;]*)");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() throws Exception {
        authSessionRepository.deleteAll();
        memberRepository.deleteAll();
        signup("dopa01", "도파민러").andExpect(status().isCreated());
    }

    @Test
    void withdrawRecordsDeletedAtAndDeletesCookie() throws Exception {
        Tokens tokens = login("dopa01");

        withdraw("Bearer " + tokens.accessToken())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("탈퇴가 완료되었습니다."))
                .andExpect(jsonPath("$.data").isEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("refreshToken=;")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Path=/api/auth/refresh")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")));

        // 행은 남기고 탈퇴 시각만 기록한다 (작성물 등이 이 회원을 계속 참조할 수 있도록).
        LocalDateTime deletedAt = jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM members WHERE login_id = ?", LocalDateTime.class, "dopa01");
        assertThat(deletedAt).isNotNull();
    }

    @Test
    void withdrawRevokesEverySessionOfTheMember() throws Exception {
        Tokens firstDevice = login("dopa01");
        Tokens secondDevice = login("dopa01");

        withdraw("Bearer " + firstDevice.accessToken()).andExpect(status().isOk());

        Integer activeSessions = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth_sessions WHERE revoked_at IS NULL", Integer.class);
        assertThat(activeSessions).isZero();
        // 두 기기 모두 액세스 토큰과 리프레시 토큰이 바로 무효가 된다.
        expectUnauthorized(withdraw("Bearer " + firstDevice.accessToken()));
        expectUnauthorized(logout("Bearer " + secondDevice.accessToken()));
        expectRefreshRejected(refresh(firstDevice.refreshToken()));
        expectRefreshRejected(refresh(secondDevice.refreshToken()));
    }

    @Test
    void withdrawnMemberCannotLogInAgain() throws Exception {
        withdraw("Bearer " + login("dopa01").accessToken()).andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"dopa01\",\"password\":\"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    void loginIdAndNicknameStayTakenAfterWithdraw() throws Exception {
        withdraw("Bearer " + login("dopa01").accessToken()).andExpect(status().isOk());

        signup("dopa01", "새닉네임").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOGIN_ID_DUPLICATED"));
        signup("dopa02", "도파민러").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NICKNAME_DUPLICATED"));
        mockMvc.perform(get("/api/members/availability").param("loginId", "dopa01"))
                .andExpect(jsonPath("$.data.available").value(false));
    }

    @Test
    void otherMembersSessionsAreUntouched() throws Exception {
        signup("dopa02", "다른회원").andExpect(status().isCreated());
        Tokens other = login("dopa02");

        withdraw("Bearer " + login("dopa01").accessToken()).andExpect(status().isOk());

        refresh(other.refreshToken()).andExpect(status().isOk());
        assertThat(jdbcTemplate.queryForObject(
                "SELECT deleted_at FROM members WHERE login_id = ?", LocalDateTime.class, "dopa02")).isNull();
    }

    @Test
    void alreadyRevokedOrExpiredSessionsKeepTheirState() throws Exception {
        Tokens loggedOut = login("dopa01");
        logout("Bearer " + loggedOut.accessToken()).andExpect(status().isOk());
        String loggedOutSessionId = jdbcTemplate.queryForObject(
                "SELECT session_id FROM auth_sessions WHERE revoked_at IS NOT NULL", String.class);
        LocalDateTime logoutTime = revokedAtOf(loggedOutSessionId);
        Tokens expired = login("dopa01");
        jdbcTemplate.update("UPDATE auth_sessions SET expires_at = ? WHERE revoked_at IS NULL",
                LocalDateTime.now(SEOUL).minusMinutes(1));

        withdraw("Bearer " + login("dopa01").accessToken()).andExpect(status().isOk());

        // 로그아웃 시각은 덮어쓰지 않고, 이미 만료된 세션은 건드리지 않는다.
        // 시각은 같은 방식으로 다시 읽어 비교한다 (SQL 조건값으로 넘기면 JVM 시간대에 따라 어긋날 수 있음).
        assertThat(revokedAtOf(loggedOutSessionId)).isEqualTo(logoutTime);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM auth_sessions WHERE revoked_at IS NULL", Integer.class))
                .isEqualTo(1);
        expectRefreshRejected(refresh(expired.refreshToken()));
    }

    @Test
    void missingOrInvalidTokenIsUnauthorized() throws Exception {
        expectUnauthorized(mockMvc.perform(delete("/api/members/me")));
        expectUnauthorized(withdraw("Bearer not-a-jwt"));
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM members WHERE deleted_at IS NOT NULL", Integer.class)).isZero();
    }

    @Test
    void swaggerMarksWithdrawAsProtected() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/members/me'].delete.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/members/me'].delete.summary").value("회원 탈퇴"));
    }

    private ResultActions signup(String loginId, String nickname) throws Exception {
        return mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content("""
                {"loginId":"%s","password":"%s","passwordConfirm":"%s","nickname":"%s"}"""
                .formatted(loginId, PASSWORD, PASSWORD, nickname)));
    }

    private Tokens login(String loginId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"%s\",\"password\":\"%s\"}".formatted(loginId, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn();
        String accessToken = JsonPath.read(
                result.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.data.accessToken");
        Matcher matcher = COOKIE_VALUE.matcher(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));
        assertThat(matcher.find()).isTrue();
        return new Tokens(accessToken, matcher.group(1));
    }

    private ResultActions withdraw(String authorization) throws Exception {
        return mockMvc.perform(delete("/api/members/me").header(HttpHeaders.AUTHORIZATION, authorization));
    }

    private ResultActions logout(String authorization) throws Exception {
        return mockMvc.perform(post("/api/auth/logout").header(HttpHeaders.AUTHORIZATION, authorization));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh").cookie(new Cookie("refreshToken", refreshToken)));
    }

    private void expectUnauthorized(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("로그인이 필요합니다."))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    private void expectRefreshRejected(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));
    }

    private LocalDateTime revokedAtOf(String sessionId) {
        return jdbcTemplate.queryForObject(
                "SELECT revoked_at FROM auth_sessions WHERE session_id = ?", LocalDateTime.class, sessionId);
    }

    private record Tokens(String accessToken, String refreshToken) {
    }
}
