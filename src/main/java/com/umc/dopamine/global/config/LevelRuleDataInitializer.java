package com.umc.dopamine.global.config;

import com.umc.dopamine.entity.LevelRule;
import com.umc.dopamine.repository.LevelRuleRepository;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * 레벨 규칙 테이블을 처음 사용할 때 기본 레벨과 계급을 등록한다.
 *
 * @author 최준혁
 */
@Component
@RequiredArgsConstructor
public class LevelRuleDataInitializer implements ApplicationRunner {

    private static final int MAX_LEVEL = 50;
    private static final int LIKES_PER_LEVEL = 5;

    private final LevelRuleRepository levelRuleRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (levelRuleRepository.count() > 0) {
            return;
        }
        List<LevelRule> rules = IntStream.rangeClosed(1, MAX_LEVEL)
                .mapToObj(level -> new LevelRule(level, (level - 1) * LIKES_PER_LEVEL, getRankName(level)))
                .toList();
        try {
            levelRuleRepository.saveAllAndFlush(rules);
        } catch (DataIntegrityViolationException exception) {
            if (levelRuleRepository.count() == 0) {
                throw exception;
            }
        }
    }

    private String getRankName(int level) {
        return switch (level / 10) {
            case 0 -> "방청객";
            case 1 -> "참고인";
            case 2 -> "배심원";
            case 3 -> "판사";
            default -> "대법관";
        };
    }
}
