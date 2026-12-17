package com.umc.dopamine.global.security;

/**
 * 인증된 현재 로그인 사용자. 컨트롤러에서 @LoginMember 로 받는다.
 *
 * @param memberId  회원 번호 (members.member_id)
 * @param sessionId 이번 로그인의 인증 세션 ID (auth_sessions.session_id)
 */
public record AuthMember(Long memberId, String sessionId) {
}
