package com.umc.dopamine.global.config;

import com.umc.dopamine.entity.TrialOption;
import java.util.List;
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

    private static final String ADD_ORDER_CHECK = "ALTER TABLE trial_options ADD CONSTRAINT %s CHECK (%s)";

    private final JdbcClient jdbcClient;

    @Override
    public void run(ApplicationArguments args) {
        if (hasOrderCheck()) {
            return;
        }

        try {
            jdbcClient.sql(ADD_ORDER_CHECK.formatted(TrialOption.ORDER_CHECK_NAME, getOrderCheck())).update();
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

    /**
     * 이미 저장된 추가 선택지의 재판 번호와 순서를 예외로 두어 기존 투표와 연결을 보존한다.
     *
     * @author 최준혁
     */
    private String getOrderCheck() {
        List<String> existingSlots = jdbcClient.sql("""
                        SELECT trial_id, display_order
                        FROM trial_options
                        WHERE display_order > :requiredCount
                        ORDER BY trial_id, display_order
                        """)
                .param("requiredCount", TrialOption.REQUIRED_COUNT)
                .query((rs, rowNumber) -> "(trial_id = " + rs.getLong("trial_id")
                        + " AND display_order = " + rs.getInt("display_order") + ")")
                .list();
        return existingSlots.isEmpty()
                ? TrialOption.ORDER_CHECK
                : TrialOption.ORDER_CHECK + " OR " + String.join(" OR ", existingSlots);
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
