package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Trial;
import com.umc.dopamine.repository.projection.TrialFeedCandidate;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrialRepository extends JpaRepository<Trial, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Trial t where t.id = :trialId")
    Optional<Trial> findByIdForUpdate(@Param("trialId") Long trialId);

    @Query("select t from Trial t join fetch t.category")
    List<Trial> findAllWithCategory();

    @Query("select t from Trial t join fetch t.category where t.id in :trialIds")
    List<Trial> findAllWithCategoryByIds(@Param("trialIds") List<Long> trialIds);

    @Query("""
            select t.id as trialId, t.createdAt as createdAt
            from Trial t
            where (:categoryId is null or t.category.id = :categoryId)
              and (case when exists (
                  select 1 from Vote v where v.id.trialId = t.id and v.id.voterId = :memberId
              ) then true else false end) = :voted
            """)
    List<TrialFeedCandidate> findFeedCandidates(
            @Param("categoryId") Long categoryId, @Param("memberId") Long memberId, @Param("voted") boolean voted);

    @Query("""
            select t.id from Trial t
            where t.id in :trialIds
              and (case when exists (
                  select 1 from Vote v where v.id.trialId = t.id and v.id.voterId = :memberId
              ) then true else false end) = :voted
            """)
    List<Long> findFeedIdsByVoteStatus(
            @Param("trialIds") List<Long> trialIds, @Param("memberId") Long memberId, @Param("voted") boolean voted);

    @Query("select t from Trial t join fetch t.category where t.category.id = :categoryId")
    List<Trial> findAllByCategoryId(@Param("categoryId") Long categoryId);

    long countByAuthorId(Long authorId);

    /** 조회수를 1 올리고 바뀐 행 수를 돌려준다. 0이면 없는 재판이다. 동시에 열어도 빠지지 않도록 DB에서 더한다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Trial t set t.viewCount = t.viewCount + 1 where t.id = :trialId")
    int incrementViewCount(@Param("trialId") Long trialId);

    @Query("""
            select t from Trial t join fetch t.category
            where t.authorId = :authorId
            order by t.createdAt desc, t.id desc
            """)
    List<Trial> findLatestByAuthorId(@Param("authorId") Long authorId, Pageable pageable);

    @Query(value = """
            select t from Vote v join Trial t on t.id = v.id.trialId
            join fetch t.category
            where v.id.voterId = :memberId
            order by v.votedAt desc, t.id desc
            """, countQuery = """
            select count(t) from Vote v join Trial t on t.id = v.id.trialId
            where v.id.voterId = :memberId
            """)
    Page<Trial> findLatestVotedTrials(@Param("memberId") Long memberId, Pageable pageable);

    /** 제목에 keyword가 들어간 재판. categoryId가 null이면 전체 카테고리에서 찾는다. keyword의 와일드카드는 미리 이스케이프(\\)해서 넘긴다. */
    @Query("""
            select t from Trial t join fetch t.category c
            where lower(t.title) like lower(concat('%', :keyword, '%')) escape '\\'
              and (:categoryId is null or c.id = :categoryId)
            """)
    List<Trial> searchByTitle(@Param("keyword") String keyword, @Param("categoryId") Long categoryId);
}
