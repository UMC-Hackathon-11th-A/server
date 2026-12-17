package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Vote;
import com.umc.dopamine.entity.VoteId;
import com.umc.dopamine.repository.projection.OptionVoteCount;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VoteRepository extends JpaRepository<Vote, VoteId> {

    /** 재판별·선택지별 전체 득표 수. 득표가 없는 선택지는 나오지 않는다. */
    @Query("""
            select v.id.trialId as trialId, v.optionId as optionId, count(v) as count
            from Vote v
            where v.id.trialId in :trialIds
            group by v.id.trialId, v.optionId
            """)
    List<OptionVoteCount> countByOption(@Param("trialIds") Collection<Long> trialIds);

    /** 재판별·선택지별 득표 수 중 since 이후에 한 투표만 센다. 인기 점수 계산에 쓴다. */
    @Query("""
            select v.id.trialId as trialId, v.optionId as optionId, count(v) as count
            from Vote v
            where v.id.trialId in :trialIds and v.votedAt >= :since
            group by v.id.trialId, v.optionId
            """)
    List<OptionVoteCount> countByOptionSince(
            @Param("trialIds") Collection<Long> trialIds, @Param("since") LocalDateTime since);

    /** 주어진 재판 중 해당 회원이 투표한 재판 번호 */
    @Query("select v.id.trialId from Vote v where v.id.voterId = :voterId and v.id.trialId in :trialIds")
    List<Long> findVotedTrialIds(@Param("voterId") Long voterId, @Param("trialIds") Collection<Long> trialIds);
}
