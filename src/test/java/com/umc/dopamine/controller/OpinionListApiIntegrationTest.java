package com.umc.dopamine.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.dopamine.entity.AuthSession;
import com.umc.dopamine.entity.Member;
import com.umc.dopamine.global.security.JwtTokenProvider;
import com.umc.dopamine.repository.AuthSessionRepository;
import com.umc.dopamine.repository.MemberRepository;
import jakarta.persistence.EntityManager;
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

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:opinion-list;MODE=MySQL;DATABASE_TO_LOWER=TRUE")
@AutoConfigureMockMvc
@Transactional
class OpinionListApiIntegrationTest {

    private static final long TRIAL_ID = 12L;
    private static final String PATH = "/api/trials/12/opinions";
    private static final String LIKE_PATH = "/api/opinions/{opinionId}/like";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private MemberRepository members;
    @Autowired private AuthSessionRepository sessions;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private Clock clock;

    private long viewerId;
    private long authorId;
    private LocalDateTime now;
    private String bearerToken;

    @BeforeEach
    void setUp() {
        now = LocalDateTime.now(clock).withNano(0);
        Member viewer = members.saveAndFlush(Member.create("opview", "테스트 해시", "조회회원", now));
        viewerId = viewer.getId();
        authorId = members.saveAndFlush(Member.create("opauthor", "테스트 해시", "작성회원", now)).getId();
        jdbc.update("""
                INSERT INTO trials (trial_id, author_id, category_id, title, body, created_at)
                SELECT ?, ?, MIN(category_id), ?, ?, ? FROM categories
                """, TRIAL_ID, authorId, "라면에 계란 넣기", "본문은 열 글자 이상입니다.", now);
        jdbc.update("""
                INSERT INTO trial_options (option_id, trial_id, label, display_order)
                VALUES (31, 12, '찬성', 1), (32, 12, '반대', 2)
                """);
        jdbc.update("INSERT INTO votes (trial_id, voter_id, option_id, voted_at) VALUES (?, ?, ?, ?)",
                TRIAL_ID, viewerId, 31, now);
        jdbc.update("INSERT INTO votes (trial_id, voter_id, option_id, voted_at) VALUES (?, ?, ?, ?)",
                TRIAL_ID, authorId, 32, now);
        String sessionId = UUID.randomUUID().toString();
        sessions.saveAndFlush(AuthSession.create(sessionId, viewer, new byte[32], now, now.plusDays(1)));
        bearerToken = "Bearer " + tokens.createAccessToken(viewerId, sessionId);
    }

    @Test
    void optionFilterRecomputesBestBeforeLatestPagination() throws Exception {
        insertOpinion(70, authorId, 1, false, 12);
        insertOpinion(71, authorId, 2, false, 12);
        insertOpinion(72, viewerId, 3, false, 12);
        insertOpinion(73, authorId, 4, false, 10);
        insertOpinion(74, authorId, 5, false, 0);
        insertOpinion(75, authorId, 6, true, 15);
        jdbc.update("""
                UPDATE opinion_likes SET cancelled_at = ? WHERE opinion_id = 70 AND liker_id = 1000
                """, now);
        jdbc.update("""
                INSERT INTO opinion_likes
                    (opinion_id, liker_id, trial_id, author_id, first_liked_at, liked_at)
                VALUES (70, ?, ?, ?, ?, ?)
                """, viewerId, TRIAL_ID, authorId, now, now);

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(5))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(70))
                .andExpect(jsonPath("$.data.content[0].likeCount").value(12))
                .andExpect(jsonPath("$.data.content[0].liked").value(true))
                .andExpect(jsonPath("$.data.content[0].isBest").value(true))
                .andExpect(jsonPath("$.data.content[2].isMine").value(true))
                .andExpect(jsonPath("$.data.content[3].opinionId").value(73))
                .andExpect(jsonPath("$.data.content[3].isBest").value(false));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .param("optionId", "32").param("sort", "latest").param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(73))
                .andExpect(jsonPath("$.data.content[0].optionLabel").value("반대"))
                .andExpect(jsonPath("$.data.content[0].isBest").value(true));
    }

    @Test
    void rejectsUnknownOptionAndViewerWithoutVote() throws Exception {
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("optionId", "999"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("OPTION_NOT_IN_TRIAL"));

        jdbc.update("DELETE FROM votes WHERE trial_id = ? AND voter_id = ?", TRIAL_ID, viewerId);
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VOTE_REQUIRED"))
                .andExpect(jsonPath("$.message").value("투표한 뒤에 의견을 볼 수 있습니다."));
    }

    @Test
    void deletesOwnOpinionKeepingLikesAndExcludingItFromTheList() throws Exception {
        insertOpinion(70, viewerId, 1, false, 1);
        insertOpinion(71, authorId, 2, false, 0);

        mockMvc.perform(delete("/api/opinions/{opinionId}", 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("의견이 삭제되었습니다."))
                .andExpect(jsonPath("$.data").value(nullValue()));

        entityManager.flush();
        assertThat(jdbc.queryForObject(
                "SELECT deleted_at FROM opinions WHERE opinion_id = 70", LocalDateTime.class)).isNotNull();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM opinion_likes WHERE opinion_id = 70 AND cancelled_at IS NULL", Long.class))
                .isEqualTo(1L);
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(71));

        mockMvc.perform(delete("/api/opinions/{opinionId}", 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
    }

    @Test
    void rejectsDeletionWithoutLoginOrOwnershipAndForMissingOpinion() throws Exception {
        insertOpinion(70, authorId, 1, false, 0);

        mockMvc.perform(delete("/api/opinions/{opinionId}", 70))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(delete("/api/opinions/{opinionId}", 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("본인이 쓴 의견만 삭제할 수 있습니다."));
        mockMvc.perform(delete("/api/opinions/{opinionId}", 999).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
    }

    @Test
    void likesCancelsAndReactivatesTheSameOpinionLike() throws Exception {
        insertOpinion(70, authorId, 1, false, 1);

        mockMvc.perform(delete(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(1))
                .andExpect(jsonPath("$.data.liked").value(false));

        mockMvc.perform(put(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.opinionId").value(70))
                .andExpect(jsonPath("$.data.likeCount").value(2))
                .andExpect(jsonPath("$.data.liked").value(true));
        LocalDateTime firstLikedAt = jdbc.queryForObject(
                "SELECT first_liked_at FROM opinion_likes WHERE opinion_id = 70 AND liker_id = ?",
                LocalDateTime.class, viewerId);
        assertThat(firstLikedAt).isNotNull();

        mockMvc.perform(put(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(2));

        mockMvc.perform(delete(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(1))
                .andExpect(jsonPath("$.data.liked").value(false));
        LocalDateTime cancelledAt = jdbc.queryForObject(
                "SELECT cancelled_at FROM opinion_likes WHERE opinion_id = 70 AND liker_id = ?",
                LocalDateTime.class, viewerId);
        assertThat(cancelledAt).isNotNull();
        mockMvc.perform(delete(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(1));
        assertThat(jdbc.queryForObject(
                "SELECT cancelled_at FROM opinion_likes WHERE opinion_id = 70 AND liker_id = ?",
                LocalDateTime.class, viewerId)).isEqualTo(cancelledAt);

        mockMvc.perform(put(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.likeCount").value(2))
                .andExpect(jsonPath("$.data.liked").value(true));
        assertThat(jdbc.queryForObject(
                "SELECT first_liked_at FROM opinion_likes WHERE opinion_id = 70 AND liker_id = ?",
                LocalDateTime.class, viewerId)).isEqualTo(firstLikedAt);
        assertThat(jdbc.queryForObject(
                "SELECT cancelled_at FROM opinion_likes WHERE opinion_id = 70 AND liker_id = ?",
                LocalDateTime.class, viewerId)).isNull();

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].likeCount").value(2))
                .andExpect(jsonPath("$.data.content[0].liked").value(true));
    }

    @Test
    void rejectsLikeForUnauthenticatedMembersNonVotersAndUnavailableOpinions() throws Exception {
        insertOpinion(70, authorId, 1, false, 0);
        insertOpinion(71, viewerId, 2, false, 0);
        insertOpinion(72, authorId, 3, true, 0);

        mockMvc.perform(put(LIKE_PATH, 70))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mockMvc.perform(delete(LIKE_PATH, 70))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put(LIKE_PATH, 71).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SELF_LIKE_NOT_ALLOWED"));
        mockMvc.perform(put(LIKE_PATH, 72).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
        mockMvc.perform(delete(LIKE_PATH, 72).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));

        jdbc.update("DELETE FROM votes WHERE trial_id = ? AND voter_id = ?", TRIAL_ID, viewerId);
        mockMvc.perform(put(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("VOTE_REQUIRED"));
        mockMvc.perform(delete(LIKE_PATH, 70).header(HttpHeaders.AUTHORIZATION, bearerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.liked").value(false));
    }

    @Test
    void returnsRepliesChipCountsAndFeaturedTitle() throws Exception {
        insertOpinion(80, authorId, 1, false, 0);
        insertOpinion(81, viewerId, 2, false, 0);
        insertOpinion(82, viewerId, 3, false, 0);
        insertOpinion(83, viewerId, 4, true, 0);
        jdbc.update("UPDATE opinions SET parent_opinion_id = 80 WHERE opinion_id IN (81, 83)");
        jdbc.update("INSERT INTO titles (title_id, name, condition_text) VALUES (900, '첫 재판', '재판 1개 작성')");
        jdbc.update("INSERT INTO member_titles (member_id, title_id, earned_at) VALUES (?, 900, ?)", authorId, now);
        jdbc.update("INSERT INTO featured_titles (member_id, title_id) VALUES (?, 900)", authorId);

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalOpinionCount").value(3))
                .andExpect(jsonPath("$.data.optionOpinionCounts.length()").value(2))
                .andExpect(jsonPath("$.data.optionOpinionCounts[0].optionId").value(31))
                .andExpect(jsonPath("$.data.optionOpinionCounts[0].opinionCount").value(2))
                .andExpect(jsonPath("$.data.optionOpinionCounts[1].optionId").value(32))
                .andExpect(jsonPath("$.data.optionOpinionCounts[1].opinionCount").value(1))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(82))
                .andExpect(jsonPath("$.data.content[0].parentOpinionId").value(nullValue()))
                .andExpect(jsonPath("$.data.content[0].featuredTitle").value(nullValue()))
                .andExpect(jsonPath("$.data.content[1].opinionId").value(81))
                .andExpect(jsonPath("$.data.content[1].parentOpinionId").value(80))
                .andExpect(jsonPath("$.data.content[2].opinionId").value(80))
                .andExpect(jsonPath("$.data.content[2].featuredTitle.titleId").value(900))
                .andExpect(jsonPath("$.data.content[2].featuredTitle.name").value("첫 재판"));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .param("parentOpinionId", "80").param("optionId", "32"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.totalOpinionCount").value(3));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("parentOpinionId", "80"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(81));
    }

    @Test
    void returnsDeletedParentMetadataAndKeepsExistingReplies() throws Exception {
        insertOpinion(80, authorId, 1, true, 12);
        insertOpinion(81, viewerId, 2, false, 0);
        insertOpinion(82, viewerId, 3, false, 0);
        insertOpinion(83, authorId, 4, true, 0);
        jdbc.update("UPDATE opinions SET parent_opinion_id = 80 WHERE opinion_id IN (81, 82)");

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("sort", "latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalOpinionCount").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(82))
                .andExpect(jsonPath("$.data.content[0].parentOpinionId").value(80))
                .andExpect(jsonPath("$.data.content[1].opinionId").value(81))
                .andExpect(jsonPath("$.data.deletedParents.length()").value(1))
                .andExpect(jsonPath("$.data.deletedParents[0].opinionId").value(80))
                .andExpect(jsonPath("$.data.deletedParents[0].message").value("삭제된 의견입니다"))
                .andExpect(jsonPath("$.data.deletedParents[0].body").doesNotExist())
                .andExpect(jsonPath("$.data.deletedParents[0].authorNickname").doesNotExist());

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .param("parentOpinionId", "80").param("size", "1").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[0].opinionId").value(82))
                .andExpect(jsonPath("$.data.deletedParents[0].opinionId").value(80));

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("parentOpinionId", "83"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.deletedParents.length()").value(0));
    }

    @Test
    void rejectsReplyListForMissingOrInvalidParent() throws Exception {
        insertOpinion(80, authorId, 1, false, 0);
        insertOpinion(81, viewerId, 2, false, 0);
        jdbc.update("UPDATE opinions SET parent_opinion_id = 80 WHERE opinion_id = 81");

        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("parentOpinionId", "81"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        mockMvc.perform(get(PATH).header(HttpHeaders.AUTHORIZATION, bearerToken).param("parentOpinionId", "999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("OPINION_NOT_FOUND"));
    }

    private void insertOpinion(long id, long author, int minute, boolean deleted, int likeCount) {
        jdbc.update("""
                INSERT INTO opinions (opinion_id, trial_id, author_id, body, created_at, deleted_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, id, TRIAL_ID, author, "테스트 의견", now.plusMinutes(minute), deleted ? now.plusHours(1) : null);
        for (int i = 0; i < likeCount; i++) {
            jdbc.update("""
                    INSERT INTO opinion_likes
                        (opinion_id, liker_id, trial_id, author_id, first_liked_at, liked_at)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, id, 1000L + i, TRIAL_ID, author, now, now);
        }
    }
}
