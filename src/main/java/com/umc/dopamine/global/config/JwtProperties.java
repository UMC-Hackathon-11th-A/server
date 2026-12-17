package com.umc.dopamine.global.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 서명 키 설정(application.yaml 의 jwt.secret, 환경변수 JWT_SECRET).
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(String secret) {
}
