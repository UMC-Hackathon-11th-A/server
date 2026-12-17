package com.umc.dopamine.global.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각을 Clock 빈으로 주입받아 테스트에서 시간을 고정·이동할 수 있게 한다.
 * DB 의 DATETIME 은 한국 시간 기준으로 저장한다.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
