package com.umc.dopamine.global.security;

/**
 * 서명·만료 검증을 통과한 액세스 JWT 의 내용.
 */
public record AccessTokenClaims(Long memberId, String sessionId) {
}
