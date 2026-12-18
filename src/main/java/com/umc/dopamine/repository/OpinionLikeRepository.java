package com.umc.dopamine.repository;

import com.umc.dopamine.entity.OpinionLike;
import com.umc.dopamine.entity.OpinionLikeId;
import com.umc.dopamine.repository.projection.TrialCount;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OpinionLikeRepository extends JpaRepository<OpinionLike, OpinionLikeId> {

    @Query("""
            select count(l) from OpinionLike l
            where l.id.opinionId = :opinionId and l.cancelledAt is null
            """)
    long countActiveByOpinionId(@Param("opinionId") Long opinionId);

    @Query("""
            select count(l) from OpinionLike l
            where l.authorId = :memberId and l.cancelledAt is null
              and exists (
                  select 1 from Opinion o
                  where o.id = l.id.opinionId and o.authorId = :memberId and o.deletedAt is null
              )
            """)
    long countReceivedActiveLikes(@Param("memberId") Long memberId);

    /** 재판별 의견 좋아요 수 중 since 이후에 활성화된 좋아요만 센다. 취소된 좋아요는 제외한다. */
    @Query("""
            select l.trialId as trialId, count(l) as count
            from OpinionLike l
            where l.trialId in :trialIds and l.cancelledAt is null and l.likedAt >= :since
            group by l.trialId
            """)
    List<TrialCount> countActiveByTrialSince(
            @Param("trialIds") Collection<Long> trialIds, @Param("since") LocalDateTime since);
}
