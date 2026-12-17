package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Opinion;
import com.umc.dopamine.repository.projection.TrialCount;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OpinionRepository extends JpaRepository<Opinion, Long> {

    /** 재판별 의견 수. 삭제된 의견은 세지 않는다. */
    @Query("""
            select o.trialId as trialId, count(o) as count
            from Opinion o
            where o.trialId in :trialIds and o.deletedAt is null
            group by o.trialId
            """)
    List<TrialCount> countByTrial(@Param("trialIds") Collection<Long> trialIds);

    /** 재판별 의견 수 중 since 이후에 쓴 의견만 센다. 인기 점수 계산에 쓴다. */
    @Query("""
            select o.trialId as trialId, count(o) as count
            from Opinion o
            where o.trialId in :trialIds and o.deletedAt is null and o.createdAt >= :since
            group by o.trialId
            """)
    List<TrialCount> countByTrialSince(
            @Param("trialIds") Collection<Long> trialIds, @Param("since") LocalDateTime since);
}
