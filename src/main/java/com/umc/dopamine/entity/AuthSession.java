package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 인증 세션(auth_sessions) 테이블 엔티티. 로그인 1회마다 한 행이 생긴다.
 * 리프레시 토큰 원문은 저장하지 않고 SHA-256 해시(32바이트)만 저장한다.
 */
@Entity
@Table(
        name = "auth_sessions",
        uniqueConstraints = @UniqueConstraint(name = "uk_auth_sessions_refresh_token_hash",
                columnNames = "refresh_token_hash")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AuthSession {

    // 서버가 생성한 UUID 문자열(36자)
    @Id
    @Column(name = "session_id", columnDefinition = "CHAR(36)")
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Member member;

    @Column(name = "refresh_token_hash", nullable = false, columnDefinition = "BINARY(32)")
    private byte[] refreshTokenHash;

    @Column(name = "created_at", nullable = false, updatable = false,
            columnDefinition = "DATETIME DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime createdAt;

    // 최초 로그인 + 7일로 고정하며 재발급해도 연장하지 않는다.
    @Column(name = "expires_at", nullable = false, columnDefinition = "DATETIME")
    private LocalDateTime expiresAt;

    @Column(name = "revoked_at", columnDefinition = "DATETIME")
    private LocalDateTime revokedAt;

    private AuthSession(String id, Member member, byte[] refreshTokenHash,
                        LocalDateTime createdAt, LocalDateTime expiresAt) {
        this.id = id;
        this.member = member;
        this.refreshTokenHash = refreshTokenHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    // 폐기되지 않았고 만료 시각 전이면 유효한 로그인 상태다.
    public boolean isActive(LocalDateTime now) {
        return revokedAt == null && now.isBefore(expiresAt);
    }

    // 로그아웃: 이 세션의 액세스 토큰과 리프레시 토큰을 모두 무효로 만든다.
    public void revoke(LocalDateTime now) {
        this.revokedAt = now;
    }

    public static AuthSession create(String id, Member member, byte[] refreshTokenHash,
                                     LocalDateTime createdAt, LocalDateTime expiresAt) {
        return new AuthSession(id, member, refreshTokenHash, createdAt, expiresAt);
    }
}
