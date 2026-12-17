package com.umc.dopamine.repository;

import com.umc.dopamine.entity.AuthSession;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 인증 세션 저장·조회.
 */
public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {

    // 토큰 검증 시 회원 상태(탈퇴 여부)도 함께 보므로 회원을 한 번에 가져온다.
    @Query("select s from AuthSession s join fetch s.member where s.id = :sessionId")
    Optional<AuthSession> findWithMemberById(@Param("sessionId") String sessionId);
}
