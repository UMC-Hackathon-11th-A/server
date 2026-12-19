package com.umc.dopamine.repository;

import com.umc.dopamine.dto.MyOpinionItem;
import com.umc.dopamine.dto.MyOpinionItem.TrialSummary;
import com.umc.dopamine.dto.OpinionListItem;
import com.umc.dopamine.dto.OpinionListItem.FeaturedTitle;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OpinionQueryRepository {

    private static final String OPINION_JOINS = """
            FROM opinions o
            JOIN votes v ON v.trial_id = o.trial_id AND v.voter_id = o.author_id
            JOIN trial_options opt ON opt.option_id = v.option_id AND opt.trial_id = o.trial_id
            JOIN members author ON author.member_id = o.author_id
            """;
    private static final String FROM_ACTIVE_OPINIONS = OPINION_JOINS + "WHERE o.deleted_at IS NULL\n";
    private static final String FILTERED_OPINIONS = FROM_ACTIVE_OPINIONS + " AND o.trial_id = :trialId\n";
    private static final String OPTION_FILTER = " AND v.option_id = :optionId\n";
    private static final String PARENT_FILTER = " AND o.parent_opinion_id = :parentOpinionId\n";
    private static final String RANKED_PARENT_FILTER = " WHERE ranked.parent_opinion_id = :parentOpinionId\n";
    // 탈퇴한 회원은 대표 칭호를 보이지 않는다. featured_titles는 회원당 한 행이라 결과가 늘어나지 않는다.
    private static final String FEATURED_TITLE = """
            (SELECT ft.title_id FROM featured_titles ft
             WHERE ft.member_id = o.author_id AND author.deleted_at IS NULL) AS featured_title_id,
            (SELECT t.name FROM featured_titles ft JOIN titles t ON t.title_id = ft.title_id
             WHERE ft.member_id = o.author_id AND author.deleted_at IS NULL) AS featured_title_name,""";
    private static final String ACTIVE_LIKE_COUNT = """
            (SELECT COUNT(*) FROM opinion_likes l
             WHERE l.opinion_id = o.opinion_id AND l.cancelled_at IS NULL)""";
    private static final String SELECT_OPINIONS = """
            WITH candidates AS (
                SELECT o.opinion_id, o.trial_id, o.parent_opinion_id,
                       CASE WHEN author.deleted_at IS NULL THEN author.nickname ELSE '탈퇴한 회원' END AS author_nickname,
                       %s
                       v.option_id, opt.label AS option_label, o.body, o.created_at, o.edited_at,
                       o.author_id = :memberId AS mine,
                       %s AS like_count,
                       EXISTS (SELECT 1 FROM opinion_likes l
                               WHERE l.opinion_id = o.opinion_id AND l.liker_id = :memberId
                                 AND l.cancelled_at IS NULL) AS liked
            """.formatted(FEATURED_TITLE, ACTIVE_LIKE_COUNT);
    private static final String RANK_CANDIDATES = """
            ), ranked AS (
                SELECT candidates.*,
                       ROW_NUMBER() OVER (
                           PARTITION BY trial_id
                           ORDER BY like_count DESC, created_at ASC, opinion_id ASC
                       ) AS recommendation_rank
                FROM candidates
            )
            """;
    private static final String BEST_FLAG = "(ranked.like_count >= 10 AND ranked.recommendation_rank <= 3) AS is_best";
    private static final String SELECT_RANKED_OPINIONS = "SELECT ranked.*, " + BEST_FLAG + "\nFROM ranked\n";
    private static final String LATEST_ORDER = " ORDER BY created_at DESC, opinion_id DESC\n";
    private static final String RECOMMENDED_ORDER = " ORDER BY recommendation_rank\n";
    private static final String PAGE_LIMIT = " LIMIT :size OFFSET :offset";
    private static final String FROM_MY_OPINIONS = OPINION_JOINS + """
            JOIN trials trial ON trial.trial_id = o.trial_id
            WHERE o.deleted_at IS NULL AND o.author_id = :memberId
            """;
    private static final String SELECT_MY_OPINIONS = """
            WITH my_page AS (
                SELECT o.opinion_id, o.trial_id, o.created_at, o.body,
                       v.option_id, opt.label AS option_label, trial.title AS trial_title
                %s
                ORDER BY o.created_at DESC, o.opinion_id DESC
                LIMIT :size OFFSET :offset
            ), candidates AS (
                SELECT o.opinion_id, o.trial_id, o.created_at, %s AS like_count
                %s
                  AND o.trial_id IN (SELECT trial_id FROM my_page)
            %s
            SELECT my_page.*, ranked.like_count, %s
            FROM my_page
            JOIN ranked ON ranked.opinion_id = my_page.opinion_id
            ORDER BY my_page.created_at DESC, my_page.opinion_id DESC
            """.formatted(FROM_MY_OPINIONS, ACTIVE_LIKE_COUNT, FROM_ACTIVE_OPINIONS, RANK_CANDIDATES, BEST_FLAG);

    private final JdbcClient jdbcClient;

    public OpinionQueryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /** 선택지·부모 의견 필터를 적용한 활성 의견 수. 필터가 null이면 그 조건을 걸지 않는다. */
    public long countByTrial(long trialId, Long optionId, Long parentOpinionId) {
        String parentFilter = parentOpinionId == null ? "" : PARENT_FILTER;
        JdbcClient.StatementSpec statement = filteredQuery("SELECT COUNT(*)\n", parentFilter, trialId, optionId);
        if (parentOpinionId != null) {
            statement = statement.param("parentOpinionId", parentOpinionId);
        }
        return statement.query(Long.class).single();
    }

    /** 재판의 활성 의견 수를 작성자가 투표한 선택지별로 센다. 의견이 없는 선택지는 결과에 없다. */
    public Map<Long, Long> countByOption(long trialId) {
        Map<Long, Long> result = new HashMap<>();
        filteredQuery("SELECT v.option_id, COUNT(*) AS opinion_count\n", " GROUP BY v.option_id", trialId, null)
                .query((rs, rowNumber) -> Map.entry(rs.getLong("option_id"), rs.getLong("opinion_count")))
                .list()
                .forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        return result;
    }

    public long countByAuthor(long memberId) {
        return jdbcClient.sql("SELECT COUNT(*)\n" + FROM_MY_OPINIONS)
                .param("memberId", memberId)
                .query(Long.class)
                .single();
    }

    public List<Long> findTopAuthorsForOption(long trialId, long optionId, long minimumLikes) {
        String select = """
                WITH candidates AS (
                    SELECT o.opinion_id, o.trial_id, o.author_id, o.created_at, v.option_id, %s AS like_count
                """.formatted(ACTIVE_LIKE_COUNT);
        String topAuthors = """
                SELECT DISTINCT ranked.author_id FROM ranked
                WHERE ranked.recommendation_rank <= 3 AND ranked.option_id = :optionId
                  AND ranked.like_count >= :minimumLikes
                """;
        return filteredQuery(select, RANK_CANDIDATES + topAuthors, trialId, null)
                .param("optionId", optionId)
                .param("minimumLikes", minimumLikes)
                .query(Long.class).list();
    }

    /**
     * 현재 페이지에 담긴 재판마다 전체 활성 의견을 기준으로 베스트 여부를 계산한다.
     *
     * @author 최준혁
     */
    public List<MyOpinionItem> findMyOpinions(long memberId, int size, long offset) {
        return jdbcClient.sql(SELECT_MY_OPINIONS)
                .param("memberId", memberId)
                .param("size", size)
                .param("offset", offset)
                .query((rs, rowNumber) -> new MyOpinionItem(
                        rs.getLong("opinion_id"),
                        rs.getLong("option_id"),
                        rs.getString("option_label"),
                        rs.getString("body"),
                        rs.getInt("like_count"),
                        rs.getBoolean("is_best"),
                        rs.getObject("created_at", LocalDateTime.class),
                        new TrialSummary(rs.getLong("trial_id"), rs.getString("trial_title"))))
                .list();
    }

    public List<OpinionListItem> findPage(long trialId, Long optionId, Long parentOpinionId, long memberId,
            boolean latestFirst, int size, long offset) {
        // 전체 후보(원댓글+답글)의 추천 순위를 계산한 뒤 부모 필터와 페이지를 적용해, 어떤 화면에서도 같은 베스트를 표시한다.
        String order = latestFirst ? LATEST_ORDER : RECOMMENDED_ORDER;
        String parentFilter = parentOpinionId == null ? "" : RANKED_PARENT_FILTER;
        JdbcClient.StatementSpec statement = filteredQuery(SELECT_OPINIONS,
                RANK_CANDIDATES + SELECT_RANKED_OPINIONS + parentFilter + order + PAGE_LIMIT, trialId, optionId);
        if (parentOpinionId != null) {
            statement = statement.param("parentOpinionId", parentOpinionId);
        }
        return statement
                .param("memberId", memberId)
                .param("size", size)
                .param("offset", offset)
                .query((rs, rowNumber) -> new OpinionListItem(
                        rs.getLong("opinion_id"),
                        rs.getObject("parent_opinion_id", Long.class),
                        rs.getString("author_nickname"),
                        toFeaturedTitle(rs.getObject("featured_title_id", Long.class),
                                rs.getString("featured_title_name")),
                        rs.getLong("option_id"),
                        rs.getString("option_label"),
                        rs.getString("body"),
                        rs.getInt("like_count"),
                        rs.getBoolean("liked"),
                        rs.getBoolean("is_best"),
                        rs.getBoolean("mine"),
                        rs.getObject("created_at", LocalDateTime.class),
                        rs.getObject("edited_at", LocalDateTime.class)))
                .list();
    }

    private FeaturedTitle toFeaturedTitle(Long titleId, String name) {
        return titleId == null ? null : new FeaturedTitle(titleId, name);
    }

    private JdbcClient.StatementSpec filteredQuery(String select, String tail, long trialId, Long optionId) {
        String filter = optionId == null ? "" : OPTION_FILTER;
        JdbcClient.StatementSpec statement = jdbcClient.sql(select + FILTERED_OPINIONS + filter + tail)
                .param("trialId", trialId);
        return optionId == null ? statement : statement.param("optionId", optionId);
    }
}
