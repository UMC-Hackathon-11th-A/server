package com.umc.dopamine.global.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * application.yaml 설정값을 record 로 묶어 빈으로 등록한다.
 */
@Configuration
@EnableConfigurationProperties({
        AuthProperties.class,
        JwtProperties.class,
        NicknamePolicyProperties.class
})
public class PropertiesConfig {
}
