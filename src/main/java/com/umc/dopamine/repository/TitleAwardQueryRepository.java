package com.umc.dopamine.repository;

import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * 칭호 지급에 필요한 활동 건수를 집계한다.
 *
 * @author 최준혁
 */
@Repository
@RequiredArgsConstructor
public class TitleAwardQueryRepository {

    private final JdbcClient jdbcClient;

    public long countPopularTrials(Long authorId, long minimumVotes) {
        return jdbcClient.sql("""
                        SELECT COUNT(*) FROM trials t
                        WHERE t.author_id = :authorId
                          AND (SELECT COUNT(*) FROM votes v WHERE v.trial_id = t.trial_id) >= :minimumVotes
                        """)
                .param("authorId", authorId)
                .param("minimumVotes", minimumVotes)
                .query(Long.class).single();
    }

    public long countCommentedCategories(Long authorId) {
        return jdbcClient.sql("""
                        SELECT COUNT(DISTINCT t.category_id)
                        FROM opinions o JOIN trials t ON t.trial_id = o.trial_id
                        WHERE o.author_id = :authorId AND o.deleted_at IS NULL AND o.parent_opinion_id IS NULL
                        """)
                .param("authorId", authorId)
                .query(Long.class).single();
    }

    public long countUnlikedComments(Long authorId) {
        return jdbcClient.sql("""
                        SELECT COUNT(*) FROM opinions o
                        WHERE o.author_id = :authorId AND o.deleted_at IS NULL AND o.parent_opinion_id IS NULL
                          AND NOT EXISTS (
                              SELECT 1 FROM opinion_likes l
                              WHERE l.opinion_id = o.opinion_id AND l.cancelled_at IS NULL
                          )
                        """)
                .param("authorId", authorId)
                .query(Long.class).single();
    }

    public long countOpposingLikes(Long authorId) {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM opinions o
                        JOIN opinion_likes l ON l.opinion_id = o.opinion_id AND l.cancelled_at IS NULL
                        JOIN votes author_vote ON author_vote.trial_id = o.trial_id AND author_vote.voter_id = o.author_id
                        JOIN votes liker_vote ON liker_vote.trial_id = o.trial_id AND liker_vote.voter_id = l.liker_id
                        WHERE o.author_id = :authorId AND o.deleted_at IS NULL
                          AND author_vote.option_id <> liker_vote.option_id
                        """)
                .param("authorId", authorId)
                .query(Long.class).single();
    }

    /**
     * 회원·칭호 복합 키로 중복 지급을 막는다. 이미 받은 칭호에는 기존 시각을 유지한다.
     *
     * @author 최준혁
     */
    public boolean insertAward(Long memberId, Long titleId, LocalDateTime earnedAt) {
        return jdbcClient.sql("""
                        INSERT IGNORE INTO member_titles (member_id, title_id, earned_at)
                        SELECT member_id, :titleId, :earnedAt FROM members
                        WHERE member_id = :memberId AND deleted_at IS NULL
                        """)
                .param("memberId", memberId)
                .param("titleId", titleId)
                .param("earnedAt", earnedAt)
                .update() == 1;
    }

    public void selectFirstEarnedTitle(Long memberId) {
        jdbcClient.sql("""
                        INSERT IGNORE INTO featured_titles (member_id, title_id)
                        SELECT member_id, title_id FROM member_titles
                        WHERE member_id = :memberId
                        ORDER BY earned_at, title_id
                        LIMIT 1
                        """)
                .param("memberId", memberId)
                .update();
    }

    /** 기존 획득 이력이 있는 회원에게도 대표 칭호가 비어 있으면 첫 칭호를 선택한다. */
    public void backfillFeaturedTitles() {
        jdbcClient.sql("""
                        INSERT IGNORE INTO featured_titles (member_id, title_id)
                        SELECT ranked.member_id, ranked.title_id
                        FROM (
                            SELECT mt.member_id, mt.title_id,
                                   ROW_NUMBER() OVER (
                                       PARTITION BY mt.member_id ORDER BY mt.earned_at, mt.title_id
                                   ) AS first_rank
                            FROM member_titles mt
                            JOIN members m ON m.member_id = mt.member_id AND m.deleted_at IS NULL
                            LEFT JOIN featured_titles f ON f.member_id = mt.member_id
                            WHERE f.member_id IS NULL
                        ) ranked
                        WHERE ranked.first_rank = 1
                        """).update();
    }
}
