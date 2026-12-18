package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Trial;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrialRepository extends JpaRepository<Trial, Long> {

    @Query("select t from Trial t join fetch t.category")
    List<Trial> findAllWithCategory();

    @Query("select t from Trial t join fetch t.category where t.category.id = :categoryId")
    List<Trial> findAllByCategoryId(@Param("categoryId") Long categoryId);

    long countByAuthorId(Long authorId);

    @Query("""
            select t from Trial t join fetch t.category
            where t.authorId = :authorId
            order by t.createdAt desc, t.id desc
            """)
    List<Trial> findLatestByAuthorId(@Param("authorId") Long authorId, Pageable pageable);

    /** 제목에 keyword가 들어간 재판. categoryId가 null이면 전체 카테고리에서 찾는다. keyword의 와일드카드는 미리 이스케이프(\\)해서 넘긴다. */
    @Query("""
            select t from Trial t join fetch t.category c
            where lower(t.title) like lower(concat('%', :keyword, '%')) escape '\\'
              and (:categoryId is null or c.id = :categoryId)
            """)
    List<Trial> searchByTitle(@Param("keyword") String keyword, @Param("categoryId") Long categoryId);
}
