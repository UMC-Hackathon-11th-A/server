package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.repository.MemberRepository;
import com.umc.dopamine.support.TestLogin;
import com.umc.dopamine.support.TestLogin.TestMember;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:nickname_update_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class NicknameUpdateControllerTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired private MockMvc mockMvc;
    @MockitoSpyBean private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private TestMember me;
    private String originalNickname;
    private int number;

    @BeforeEach
    void setUp() throws Exception {
        number = SEQUENCE.incrementAndGet();
        originalNickname = "기존닉" + number;
        me = TestLogin.signUpAndLogin(mockMvc, "nick%03d".formatted(number), originalNickname);
    }

    @Test
    void 내_닉네임을_변경하고_DB에_저장한다() throws Exception {
        TestMember other = signUpOther("다른회원" + number);
        String otherName = memberRepository.findById(other.memberId()).orElseThrow().getNickname();

        update("{\"nickname\":\"새닉네임\"}", me.authorization())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("닉네임이 변경되었습니다."))
                .andExpect(jsonPath("$.data.nickname").value("새닉네임"));

        assertThat(memberRepository.findById(me.memberId()).orElseThrow().getNickname()).isEqualTo("새닉네임");
        assertThat(memberRepository.findById(other.memberId()).orElseThrow().getNickname()).isEqualTo(otherName);
        assertThat(memberRepository.existsByNickname(originalNickname)).isFalse();
        assertThat(memberRepository.existsByNickname("새닉네임")).isTrue();
    }

    @Test
    void 현재_닉네임과_같으면_그대로_성공한다() throws Exception {
        update("{\"nickname\":\"" + originalNickname + "\"}", me.authorization())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value(originalNickname));
        assertThat(memberRepository.findById(me.memberId()).orElseThrow().getNickname())
                .isEqualTo(originalNickname);
    }

    @Test
    void 닉네임_누락과_형식_오류는_400이다() throws Exception {
        for (String body : List.of("", "{}", "{\"nickname\":null}", "{\"nickname\":\"\"}",
                "{\"nickname\":\"가\"}", "{\"nickname\":\"가 나\"}", "{\"nickname\":\"abcdefghijk\"}")) {
            update(body, me.authorization())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.message").value("닉네임은 한글·영문·숫자 2~10자여야 합니다."));
        }
    }

    @Test
    void 금칙어가_포함되면_400이다() throws Exception {
        update("{\"nickname\":\"관리자1\"}", me.authorization())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("NICKNAME_FORBIDDEN_WORD"))
                .andExpect(jsonPath("$.message").value("사용할 수 없는 닉네임입니다."));
    }

    @Test
    void 다른_회원이나_탈퇴_회원의_닉네임은_409이다() throws Exception {
        TestMember other = signUpOther("예약닉" + number);
        update("{\"nickname\":\"예약닉" + number + "\"}", me.authorization())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NICKNAME_DUPLICATED"))
                .andExpect(jsonPath("$.message").value("이미 사용 중인 닉네임입니다."));

        mockMvc.perform(delete("/api/members/me").header(HttpHeaders.AUTHORIZATION, other.authorization()))
                .andExpect(status().isOk());
        update("{\"nickname\":\"예약닉" + number + "\"}", me.authorization())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("NICKNAME_DUPLICATED"));
    }

    @Test
    void 토큰이_없거나_무효하거나_탈퇴한_회원이면_401이다() throws Exception {
        update("{\"nickname\":\"새닉네임\"}", null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        update("{\"nickname\":\"새닉네임\"}", "Bearer invalid")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(delete("/api/members/me").header(HttpHeaders.AUTHORIZATION, me.authorization()))
                .andExpect(status().isOk());
        update("{\"nickname\":\"새닉네임\"}", me.authorization())
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 동시_변경은_둘_다_중복_확인을_통과해도_한_명만_성공한다() throws Exception {
        TestMember other = signUpOther("다른회원" + number);
        String target = "경합닉" + number;
        CountDownLatch bothChecked = new CountDownLatch(2);
        CountDownLatch allowUpdate = new CountDownLatch(1);
        AtomicInteger checks = new AtomicInteger();
        doAnswer(invocation -> {
            String nickname = invocation.getArgument(0);
            boolean exists = jdbcTemplate.queryForObject(
                    "select count(*) from members where nickname = ?", Long.class, nickname) > 0;
            if (target.equals(nickname) && checks.incrementAndGet() <= 2) {
                assertThat(exists).isFalse();
                bothChecked.countDown();
                if (!allowUpdate.await(10, TimeUnit.SECONDS)) {
                    throw new AssertionError("닉네임 변경 경쟁을 시작하지 못했습니다.");
                }
            }
            return exists;
        }).when(memberRepository).existsByNickname(anyString());

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> first = executor.submit(() -> updateForRace(target, me.authorization()));
            Future<MvcResult> second = executor.submit(() -> updateForRace(target, other.authorization()));
            assertThat(bothChecked.await(10, TimeUnit.SECONDS)).isTrue();
            allowUpdate.countDown();
            MvcResult a = first.get(15, TimeUnit.SECONDS);
            MvcResult b = second.get(15, TimeUnit.SECONDS);
            assertThat(List.of(a.getResponse().getStatus(), b.getResponse().getStatus()))
                    .containsExactlyInAnyOrder(200, 409);
            assertThat(List.of(
                    JsonPath.read(a.getResponse().getContentAsString(), "$.code"),
                    JsonPath.read(b.getResponse().getContentAsString(), "$.code")))
                    .containsExactlyInAnyOrder("OK", "NICKNAME_DUPLICATED");
            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from members where nickname = ?", Long.class, target)).isEqualTo(1);
        } finally {
            allowUpdate.countDown();
            executor.shutdownNow();
        }
    }

    private TestMember signUpOther(String nickname) throws Exception {
        return TestLogin.signUpAndLogin(mockMvc, "othr%03d".formatted(number), nickname);
    }

    private ResultActions update(String body, String authorization) throws Exception {
        var builder = patch("/api/members/me").contentType(MediaType.APPLICATION_JSON).content(body);
        if (authorization != null) {
            builder.header(HttpHeaders.AUTHORIZATION, authorization);
        }
        return mockMvc.perform(builder);
    }

    private MvcResult updateForRace(String nickname, String authorization) throws Exception {
        return update("{\"nickname\":\"" + nickname + "\"}", authorization).andReturn();
    }
}
