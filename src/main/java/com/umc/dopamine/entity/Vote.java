package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 투표(votes) 테이블 엔티티. 재판당 회원 한 명의 투표 한 건이다.
 * 투표 기능은 3번이 구현하며, 여기서는 재판 목록 집계에 필요한 조회를 위해 정의한다.
 */
@Entity
@Table(name = "votes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Vote {

    @EmbeddedId
    private VoteId id;

    @Column(name = "option_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long optionId;

    @Column(name = "voted_at", nullable = false, updatable = false,
            columnDefinition = "DATETIME DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime votedAt;

    public Vote(Long trialId, Long voterId, Long optionId) {
        this(trialId, voterId, optionId, null);
    }

    public Vote(Long trialId, Long voterId, Long optionId, LocalDateTime votedAt) {
        this.id = new VoteId(trialId, voterId);
        this.optionId = optionId;
        this.votedAt = votedAt;
    }

    @PrePersist
    void onCreate() {
        if (votedAt == null) {
            votedAt = LocalDateTime.now();
        }
    }
}
