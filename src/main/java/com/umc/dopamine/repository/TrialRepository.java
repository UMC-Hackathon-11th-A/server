package com.umc.dopamine.repository;

import com.umc.dopamine.entity.Trial;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TrialRepository extends JpaRepository<Trial, Long> {

    @Query("select t from Trial t join fetch t.category where t.category.id = :categoryId")
    List<Trial> findAllByCategoryId(@Param("categoryId") Long categoryId);
}
