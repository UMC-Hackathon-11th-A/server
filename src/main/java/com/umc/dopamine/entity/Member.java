package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Duration;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원(members) 테이블 엔티티. 로그인 정보와 로그인 실패·잠금 상태를 가진다.
 * 컬럼 타입은 Notion "데이터베이스 설계"의 members 정의를 따른다.
 */
@Entity
@Table(
        name = "members",
        uniqueConstraints = {
                // 동시 가입 경합 시 어느 값이 중복인지 구분할 수 있도록 제약 이름을 고정한다.
                @UniqueConstraint(name = Member.UK_LOGIN_ID, columnNames = "login_id"),
                @UniqueConstraint(name = Member.UK_NICKNAME, columnNames = "nickname")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    public static final String UK_LOGIN_ID = "uk_members_login_id";
    public static final String UK_NICKNAME = "uk_members_nickname";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id", columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "login_id", nullable = false, length = 8)
    private String loginId;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Column(name = "nickname", nullable = false, length = 10)
    private String nickname;

    @Column(name = "failed_login_count", nullable = false, columnDefinition = "INT UNSIGNED DEFAULT 0")
    private int failedLoginCount;

    @Column(name = "locked_until", columnDefinition = "DATETIME")
    private LocalDateTime lockedUntil;

    @Column(name = "created_at", nullable = false, updatable = false,
            columnDefinition = "DATETIME DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime createdAt;

    @Column(name = "deleted_at", columnDefinition = "DATETIME")
    private LocalDateTime deletedAt;

    private Member(String loginId, String passwordHash, String nickname, LocalDateTime createdAt) {
        this.loginId = loginId;
        this.passwordHash = passwordHash;
        this.nickname = nickname;
        this.failedLoginCount = 0;
        this.createdAt = createdAt;
    }

    public static Member create(String loginId, String passwordHash, String nickname, LocalDateTime now) {
        return new Member(loginId, passwordHash, nickname, now);
    }

    public boolean isDeleted() {
        return deletedAt != null;
    }

    public boolean isLocked(LocalDateTime now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    // 제한 시간이 지난 잠금은 풀고 실패 횟수를 다시 0부터 센다.
    public void releaseExpiredLock(LocalDateTime now) {
        if (lockedUntil != null && !now.isBefore(lockedUntil)) {
            lockedUntil = null;
            failedLoginCount = 0;
        }
    }

    // 실패 횟수가 기준에 도달하면 지금부터 잠금 시간만큼 로그인을 막는다.
    public void recordLoginFailure(LocalDateTime now, int maxFailures, Duration lockDuration) {
        failedLoginCount++;
        if (failedLoginCount >= maxFailures) {
            lockedUntil = now.plus(lockDuration);
        }
    }

    public void recordLoginSuccess() {
        failedLoginCount = 0;
        lockedUntil = null;
    }

    public void changeNickname(String nickname) {
        this.nickname = nickname;
    }

    // 탈퇴: 행은 지우지 않고 탈퇴 시각만 남긴다. 작성물·투표·의견·좋아요는 이 회원을 계속 참조한다.
    public void withdraw(LocalDateTime now) {
        this.deletedAt = now;
    }
}
