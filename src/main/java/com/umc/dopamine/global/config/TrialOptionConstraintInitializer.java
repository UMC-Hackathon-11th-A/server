package com.umc.dopamine.global.config;

import com.umc.dopamine.entity.TrialOption;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * 서버 시작 시 기존 재판 선택지 테이블에도 표시 순서 제한을 적용한다.
 *
 * @author 최준혁
 */
@Component
@RequiredArgsConstructor
public class TrialOptionConstraintInitializer implements ApplicationRunner {

    private static final String ADD_ORDER_CHECK = "ALTER TABLE trial_options ADD CONSTRAINT %s CHECK (%s)"
            .formatted(TrialOption.ORDER_CHECK_NAME, TrialOption.ORDER_CHECK);

    private final JdbcClient jdbcClient;

    @Override
    public void run(ApplicationArguments args) {
        if (hasOrderCheck()) {
            return;
        }

        try {
            jdbcClient.sql(ADD_ORDER_CHECK).update();
        } catch (DataAccessException exception) {
            if (hasOrderCheck()) {
                return;
            }
            throw new IllegalStateException("재판 선택지 표시 순서 제약을 DB에 추가하지 못했습니다.", exception);
        }

        if (!hasOrderCheck()) {
            throw new IllegalStateException("재판 선택지 표시 순서 제약이 DB에서 활성화되지 않았습니다.");
        }
    }

    private boolean hasOrderCheck() {
        return jdbcClient.sql("""
                        SELECT COUNT(*)
                        FROM information_schema.table_constraints
                        WHERE table_schema = SCHEMA()
                          AND LOWER(table_name) = 'trial_options'
                          AND LOWER(constraint_name) = :constraintName
                          AND constraint_type = 'CHECK'
                          AND enforced = 'YES'
                        """)
                .param("constraintName", TrialOption.ORDER_CHECK_NAME)
                .query(Long.class)
                .single() > 0;
    }
}
