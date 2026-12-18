package com.umc.dopamine.repository;

import com.umc.dopamine.dto.CategoryResponse;
import com.umc.dopamine.entity.Category;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** 카테고리별 재판 수를 한 번의 쿼리로 가져온다. 재판이 없는 카테고리도 0으로 포함한다. */
    @Query("""
            select new com.umc.dopamine.dto.CategoryResponse(c.id, c.name, c.description, count(t))
            from Category c left join Trial t on t.category = c
            group by c.id, c.name, c.description
            order by c.id
            """)
    List<CategoryResponse> findAllWithTrialCount();
}
