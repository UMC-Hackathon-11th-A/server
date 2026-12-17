package com.umc.dopamine.dto;

import java.time.Duration;

/**
 * 토큰 재발급 서비스 결과. 컨트롤러가 본문(response)과 쿠키(새 리프레시 토큰)를 나눠 응답한다.
 * refreshTokenMaxAge 는 세션 만료까지 남은 시간이다 (재발급해도 만료 시각은 늘어나지 않는다).
 */
public record RefreshResult(
        RefreshResponse response,
        String refreshToken,
        Duration refreshTokenMaxAge
) {
}
