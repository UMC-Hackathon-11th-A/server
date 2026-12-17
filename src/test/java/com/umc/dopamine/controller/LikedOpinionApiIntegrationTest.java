package com.umc.dopamine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.AuthSession;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.security.JwtTokenProvider;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 인증, 좋아요 표시 조건과 페이지 응답을 검증한다.
 *
 * @author 최준혁
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:liked-opinions;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
@Transactional
class LikedOpinionApiIntegrationTest {

    private static final String PATH = "/api/members/me/liked-opinions";
    private static final long TRIAL_ID = 12L;
    private static final LocalDateTime LIKED_AT = LocalDateTime.of(2026, 12, 17, 12, 0, 30);

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private AuthSessionRepository authSessionRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private Clock clock;

    private long memberId;
    private long authorId;
    private String bearerToken;

    @BeforeEach
    void setUp() {
        // 재판 엔티티가 병합되기 전에도 실제 ERD의 조회 컬럼으로 검증한다.
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS trials (
                    trial_id BIGINT PRIMARY KEY,
                    title VARCHAR(40) NOT NULL
                )
                """);
        jdbcTemplate.update("INSERT INTO trials (trial_id, title) VALUES (?, ?)", TRIAL_ID, "라면에 계란 넣기");

        LocalDateTime now = LocalDateTime.now(clock);
        Member member = memberRepository.saveAndFlush(Member.create("dopa01", "테스트 해시", "조회회원", now));
        memberId = member.getId();
        authorId = memberRepository.saveAndFlush(Member.create("dopa02", "테스트 해시", "작성회원", now)).getId();

        String sessionId = UUID.randomUUID().toString();
        authSessionRepository.saveAndFlush(AuthSession.create(sessionId, member, new byte[32], now, now.plusDays(1)));
        bearerToken = "Bearer " + jwtTokenProvider.createAccessToken(memberId, sessionId);
    }

    @Test
    void 현재_회원의_활성_좋아요만_최신순으로_조회한다() throws Exception {
        insertOpinion(70L, "오래된 의견", null);
        insertOpinion(77L, "최근 의견", null);
        insertOpinion(78L, "같은 시각의 의견", null);
        insertOpinion(79L, "좋아요를 취소한 의견", null);
        insertOpinion(80L, "삭제된 의견", LIKED_AT);
        insertOpinion(81L, "다른 회원만 좋아요한 의견", null);
        insertLike(70L, memberId, LIKED_AT.minusMinutes(1), null);
        insertLike(77L, memberId, LIKED_AT, null);
        insertLike(78L, memberId, LIKED_AT, null);
        insertLike(79L, memberId, LIKED_AT.plusMinutes(1), LIKED_AT.plusMinutes(2));
        insertLike(80L, memberId, LIKED_AT, null);
        insertLike(81L, 999L, LIKED_AT, null);
        insertLike(77L, 998L, LIKED_AT, null);
        insertLike(77L, 999L, LIKED_AT, LIKED_AT.plusMinutes(1));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(78))
                .andExpect(jsonPath("$.data.content[1].opinionId").value(77))
                .andExpect(jsonPath("$.data.content[1].body").value("최근 의견"))
                .andExpect(jsonPath("$.data.content[1].authorNickname").value("작성회원"))
                .andExpect(jsonPath("$.data.content[1].likeCount").value(2))
                .andExpect(jsonPath("$.data.content[1].likedAt").value("2026-12-17T12:00:30"))
                .andExpect(jsonPath("$.data.content[1].trial.trialId").value(12))
                .andExpect(jsonPath("$.data.content[1].trial.title").value("라면에 계란 넣기"));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(70))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 탈퇴한_작성자의_의견을_보존하고_닉네임을_가린다() throws Exception {
        insertOpinion(77L, "보존된 의견", null);
        insertLike(77L, memberId, LIKED_AT, null);
        jdbcTemplate.update("UPDATE members SET deleted_at = ? WHERE member_id = ?", LIKED_AT, authorId);

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.content[0].body").value("보존된 의견"))
                .andExpect(jsonPath("$.data.content[0].authorNickname").value("탈퇴한 회원"));
    }

    @Test
    void 빈_목록은_빈_배열로_응답한다() throws Exception {
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 페이지_범위를_벗어나면_입력_오류로_응답한다() throws Exception {
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("size", "51"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    void 토큰이_없으면_조회할_수_없다() throws Exception {
        mockMvc.perform(get(PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private void insertOpinion(long opinionId, String body, LocalDateTime deletedAt) {
        jdbcTemplate.update("""
                INSERT INTO opinions (opinion_id, trial_id, author_id, body, created_at, deleted_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, opinionId, TRIAL_ID, authorId, body, LIKED_AT.minusHours(1), deletedAt);
    }

    private void insertLike(long opinionId, long likerId, LocalDateTime likedAt, LocalDateTime cancelledAt) {
        jdbcTemplate.update("""
                INSERT INTO opinion_likes (opinion_id, liker_id, trial_id, author_id, first_liked_at, liked_at, cancelled_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, opinionId, likerId, TRIAL_ID, authorId, likedAt.minusDays(1), likedAt, cancelledAt);
    }
}
