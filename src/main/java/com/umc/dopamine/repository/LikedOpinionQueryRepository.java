package com.umc.dopamine.repository;

import com.umc.dopamine.dto.LikedOpinionResponse.Item;
import com.umc.dopamine.dto.LikedOpinionResponse.TrialSummary;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * 활성 좋아요와 공개 가능한 의견을 함께 조회한다.
 *
 * @author 최준혁
 */
@Repository
public class LikedOpinionQueryRepository {

    private static final String FROM_ACTIVE_LIKES = """
            FROM opinion_likes mine
            JOIN opinions opinion ON opinion.opinion_id = mine.opinion_id
            JOIN trials trial ON trial.trial_id = opinion.trial_id
            JOIN members author ON author.member_id = opinion.author_id
            WHERE mine.liker_id = :memberId
              AND mine.cancelled_at IS NULL
              AND opinion.deleted_at IS NULL
            """;

    private static final String SELECT_ITEMS = """
            SELECT opinion.opinion_id,
                   opinion.body,
                   CASE WHEN author.deleted_at IS NULL THEN author.nickname ELSE '탈퇴한 회원' END AS author_nickname,
                   (SELECT COUNT(*)
                    FROM opinion_likes reaction
                    WHERE reaction.opinion_id = opinion.opinion_id
                      AND reaction.cancelled_at IS NULL) AS like_count,
                   mine.liked_at,
                   trial.trial_id,
                   trial.title
            """;

    private final JdbcClient jdbcClient;

    public LikedOpinionQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public long countByMemberId(long memberId) {
        return jdbcClient.sql("SELECT COUNT(*)\n" + FROM_ACTIVE_LIKES)
                .param("memberId", memberId)
                .query(Long.class)
                .single();
    }

    public List<Item> findByMemberId(long memberId, int size, long offset) {
        return jdbcClient.sql(SELECT_ITEMS + FROM_ACTIVE_LIKES + """
                ORDER BY mine.liked_at DESC, opinion.opinion_id DESC
                LIMIT :size OFFSET :offset
                """)
                .param("memberId", memberId)
                .param("size", size)
                .param("offset", offset)
                .query((rs, rowNumber) -> new Item(
                        rs.getLong("opinion_id"),
                        rs.getString("body"),
                        rs.getString("author_nickname"),
                        rs.getInt("like_count"),
                        rs.getObject("liked_at", LocalDateTime.class),
                        new TrialSummary(rs.getLong("trial_id"), rs.getString("title"))
                ))
                .list();
    }
}
