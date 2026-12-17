package com.umc.dopamine.repository;

import com.umc.dopamine.entity.AuthSession;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 인증 세션 저장. 재발급·로그아웃 API 에서 조회 메서드를 추가해 사용한다.
 */
public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {
}
