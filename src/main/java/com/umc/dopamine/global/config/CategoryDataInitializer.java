package com.umc.dopamine.global.config;

import com.umc.dopamine.entity.Category;
import com.umc.dopamine.repository.CategoryRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 고정 카테고리 5개를 서버 시작 시 비어 있을 때만 넣는다. */
@Component
@RequiredArgsConstructor
public class CategoryDataInitializer implements ApplicationRunner {

    private static final List<String> DEFAULT_CATEGORIES = List.of("자유", "연애", "스포츠", "연예", "정치/시사");

    private final CategoryRepository categoryRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (categoryRepository.count() > 0) {
            return;
        }
        categoryRepository.saveAll(DEFAULT_CATEGORIES.stream().map(Category::new).toList());
    }
}
