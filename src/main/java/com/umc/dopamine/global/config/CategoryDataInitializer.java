package com.umc.dopamine.global.config;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.repository.CategoryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 고정 카테고리를 초기화하고 기존 카테고리에 설명을 채운다.
 *
 * @author 최준혁
 */
@Component
@RequiredArgsConstructor
public class CategoryDataInitializer implements ApplicationRunner {

    private static final List<CategoryDefinition> DEFAULT_CATEGORIES = List.of(
            new CategoryDefinition("자유", "아무 주제나 자유롭게"),
            new CategoryDefinition("연애", "썸 · 연애 · 결혼 갈등"),
            new CategoryDefinition("스포츠", "판정 · 이적 · 팬 논쟁"),
            new CategoryDefinition("연예", "방송 · 아이돌 · 드라마"),
            new CategoryDefinition("정치/시사", "사회 이슈 · 정책 찬반"));

    private final CategoryRepository categoryRepository;
    private final JdbcClient jdbcClient;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        if (categoryRepository.count() == 0) {
            categoryRepository.saveAll(DEFAULT_CATEGORIES.stream()
                    .map(category -> new Category(category.name(), category.description()))
                    .toList());
        }

        for (CategoryDefinition category : DEFAULT_CATEGORIES) {
            jdbcClient.sql("""
                            UPDATE categories SET description = :description
                            WHERE name = :name AND (description IS NULL OR TRIM(description) = '')
                            """)
                    .param("name", category.name())
                    .param("description", category.description())
                    .update();
        }
        jdbcClient.sql("UPDATE categories SET description = name WHERE description IS NULL OR TRIM(description) = ''")
                .update();
        enforceRequiredDescription();
    }

    private void enforceRequiredDescription() {
        String nullable = jdbcClient.sql("""
                        SELECT is_nullable FROM information_schema.columns
                        WHERE table_schema = SCHEMA() AND LOWER(table_name) = 'categories'
                          AND LOWER(column_name) = 'description'
                        """)
                .query(String.class)
                .single();
        if ("YES".equals(nullable)) {
            String product = jdbcTemplate.execute((ConnectionCallback<String>)
                    connection -> connection.getMetaData().getDatabaseProductName());
            String sql = "H2".equals(product)
                    ? "ALTER TABLE categories ALTER COLUMN description SET NOT NULL"
                    : "ALTER TABLE categories MODIFY COLUMN description VARCHAR(255) NOT NULL";
            jdbcTemplate.execute(sql);
        }
    }

    private record CategoryDefinition(String name, String description) {
    }
}
