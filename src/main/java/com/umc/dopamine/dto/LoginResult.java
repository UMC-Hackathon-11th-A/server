package com.umc.dopamine.dto;

/**
 * 로그인 서비스 결과. 컨트롤러가 본문(response)과 쿠키(refreshToken)를 나눠 응답한다.
 */
public record LoginResult(
        LoginResponse response,
        String refreshToken
) {
}
