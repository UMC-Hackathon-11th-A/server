package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.Member;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 회원가입·중복 확인·로그인 API 통합 테스트 (MockMvc + H2).
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthApiIntegrationTest {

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

    @BeforeEach
    void cleanUp() {
        authSessionRepository.deleteAll();
        memberRepository.deleteAll();
    }

    // ---------- 중복 확인 ----------

    @Test
    void loginIdAvailability() throws Exception {
        mockMvc.perform(get("/api/members/availability").param("loginId", "dopa01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("요청이 성공했습니다."))
                .andExpect(jsonPath("$.data.available").value(true));

        signup("dopa01", "도파민러").andExpect(status().isCreated());

        mockMvc.perform(get("/api/members/availability").param("loginId", "dopa01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false));
    }

    @Test
    void loginIdAvailabilityRejectsInvalidFormat() throws Exception {
        mockMvc.perform(get("/api/members/availability").param("loginId", "Dopa"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("아이디는 영문 소문자와 숫자 4~8자여야 합니다."))
                .andExpect(jsonPath("$.data").isEmpty());
    }

    @Test
    void nicknameAvailability() throws Exception {
        signup("dopa01", "도파민러").andExpect(status().isCreated());

        mockMvc.perform(get("/api/members/availability").param("nickname", "도파민러"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false));
        mockMvc.perform(get("/api/members/availability").param("nickname", "새닉네임"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(true));
        mockMvc.perform(get("/api/members/availability").param("nickname", "도"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("닉네임은 한글·영문·숫자 2~10자여야 합니다."));
        mockMvc.perform(get("/api/members/availability").param("nickname", "운영자님"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NICKNAME_FORBIDDEN_WORD"))
                .andExpect(jsonPath("$.message").value("사용할 수 없는 닉네임입니다."));
    }

    @Test
    void availabilityNeedsExactlyOneParameter() throws Exception {
        mockMvc.perform(get("/api/members/availability"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get("/api/members/availability").param("loginId", "dopa01").param("nickname", "도파민러"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    // ---------- 회원가입 ----------

    @Test
    void signupCreatesMember() throws Exception {
        signup("dopa01", "도파민러")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("CREATED"))
                .andExpect(jsonPath("$.message").value("가입이 완료되었습니다."))
                .andExpect(jsonPath("$.data.memberId").isNumber());

        Member member = memberRepository.findByLoginId("dopa01").orElseThrow();
        assertThat(member.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2");
        assertThat(member.getCreatedAt()).isNotNull();
    }

    @Test
    void signupReturnsSpecErrorCodes() throws Exception {
        signupWith("{\"loginId\":\"dopa01\",\"password\":\"dopa1234!\",\"nickname\":\"도파민러\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("입력값을 확인해 주세요."));
        signupWith(body("dopa0123", "dopa0123", "dopa0123", "도파민러"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_SAME_AS_LOGIN_ID"));
        signupWith(body("dopa01", PASSWORD, "other1234", "도파민러"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_MISMATCH"));
        signupWith(body("dopa01", PASSWORD, PASSWORD, "admin01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NICKNAME_FORBIDDEN_WORD"));
        signupWith("{not json")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void signupRejectsDuplicates() throws Exception {
        signup("dopa01", "도파민러").andExpect(status().isCreated());

        signup("dopa01", "다른닉네임")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOGIN_ID_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 사용 중인 아이디입니다."));
        signup("dopa02", "도파민러")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NICKNAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 사용 중인 닉네임입니다."));
    }

    // ---------- 로그인 ----------

    @Test
    void loginIssuesTokensCookieAndSession() throws Exception {
        signup("dopa01", "도파민러").andExpect(status().isCreated());

        MvcResult result = login("dopa01", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.memberId").isNumber())
                .andExpect(jsonPath("$.data.nickname").value("도파민러"))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("refreshToken=")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("Secure")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Lax")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/auth/refresh")))
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=604800")))
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).contains("accessToken");
        assertThat(authSessionRepository.count()).isEqualTo(1);
        Integer hashLength = jdbcTemplate.queryForObject(
                "SELECT LENGTH(refresh_token_hash) FROM auth_sessions", Integer.class);
        assertThat(hashLength).isEqualTo(32);
    }

    @Test
    void loginFailures() throws Exception {
        signup("dopa01", "도파민러").andExpect(status().isCreated());

        loginWith("{\"loginId\":\"dopa01\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("아이디와 비밀번호를 입력해 주세요."));
        login("nobody", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"))
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 올바르지 않습니다."))
                .andExpect(header().doesNotExist("Set-Cookie"));
        login("dopa01", "wrong1234")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    void deletedMemberCannotLogin() throws Exception {
        signup("dopa01", "도파민러").andExpect(status().isCreated());
        jdbcTemplate.update("UPDATE members SET deleted_at = ? WHERE login_id = ?", LocalDateTime.now(SEOUL), "dopa01");

        login("dopa01", PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("LOGIN_FAILED"));
    }

    @Test
    void fiveFailuresLockLoginUntilOneMinutePasses() throws Exception {
        signup("dopa01", "도파민러").andExpect(status().isCreated());

        for (int i = 0; i < 5; i++) {
            login("dopa01", "wrong1234").andExpect(status().isUnauthorized());
        }
        Member locked = memberRepository.findByLoginId("dopa01").orElseThrow();
        assertThat(locked.getFailedLoginCount()).isEqualTo(5);
        assertThat(locked.getLockedUntil()).isNotNull();

        login("dopa01", PASSWORD)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("LOGIN_LOCKED"))
                .andExpect(jsonPath("$.message").value("로그인 시도가 너무 많습니다. 1분 후 다시 시도해 주세요."));

        // 1분이 지난 상태를 만들기 위해 잠금 종료 시각을 과거로 옮긴다.
        jdbcTemplate.update("UPDATE members SET locked_until = ? WHERE login_id = ?",
                LocalDateTime.now(SEOUL).minusSeconds(1), "dopa01");

        login("dopa01", PASSWORD).andExpect(status().isOk());
        Member unlocked = memberRepository.findByLoginId("dopa01").orElseThrow();
        assertThat(unlocked.getFailedLoginCount()).isZero();
        assertThat(unlocked.getLockedUntil()).isNull();
    }

    private ResultActions signup(String loginId, String nickname) throws Exception {
        return signupWith(body(loginId, PASSWORD, PASSWORD, nickname));
    }

    private ResultActions signupWith(String json) throws Exception {
        return mockMvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions login(String loginId, String password) throws Exception {
        return loginWith("{\"loginId\":\"" + loginId + "\",\"password\":\"" + password + "\"}");
    }

    private ResultActions loginWith(String json) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String body(String loginId, String password, String passwordConfirm, String nickname) {
        return "{\"loginId\":\"" + loginId + "\",\"password\":\"" + password
                + "\",\"passwordConfirm\":\"" + passwordConfirm + "\",\"nickname\":\"" + nickname + "\"}";
    }
}
