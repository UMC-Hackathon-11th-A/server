package com.umc.dopamine.repository;

import com.umc.dopamine.entity.AuthSession;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 인증 세션 저장·조회.
 */
public interface AuthSessionRepository extends JpaRepository<AuthSession, String> {

    // 토큰 검증 시 회원 상태(탈퇴 여부)도 함께 보므로 회원을 한 번에 가져온다.
    @Query("select s from AuthSession s join fetch s.member where s.id = :sessionId")
    Optional<AuthSession> findWithMemberById(@Param("sessionId") String sessionId);

    // 재발급: 쿠키 토큰의 해시로 세션을 찾는다. 회원 탈퇴 여부도 함께 본다.
    @Query("select s from AuthSession s join fetch s.member where s.refreshTokenHash = :refreshTokenHash")
    Optional<AuthSession> findWithMemberByRefreshTokenHash(@Param("refreshTokenHash") byte[] refreshTokenHash);

    // 재발급: 옛 해시가 그대로이고 유효한 세션일 때만 새 해시로 바꾼다.
    // 같은 토큰으로 동시에 요청해도 한 요청만 1을 받고 나머지는 0을 받는다.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update AuthSession s set s.refreshTokenHash = :newHash
            where s.id = :sessionId
              and s.refreshTokenHash = :oldHash
              and s.revokedAt is null
              and s.expiresAt > :now""")
    int rotateRefreshToken(@Param("sessionId") String sessionId,
                           @Param("oldHash") byte[] oldHash,
                           @Param("newHash") byte[] newHash,
                           @Param("now") LocalDateTime now);

    // 탈퇴: 이 회원의 아직 유효한 세션을 모두 폐기한다. 모든 기기의 액세스·리프레시 토큰이 바로 무효가 된다.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update AuthSession s set s.revokedAt = :now
            where s.member.id = :memberId
              and s.revokedAt is null
              and s.expiresAt > :now""")
    int revokeAllActiveByMemberId(@Param("memberId") Long memberId, @Param("now") LocalDateTime now);
}
