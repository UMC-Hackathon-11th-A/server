package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 의견 좋아요(opinion_likes) 테이블 엔티티. 좋아요 기능은 4번이 구현하며,
 * 여기서는 인기 점수의 의견 좋아요 수 집계에 필요한 조회를 위해 정의한다.
 */
@Entity
@Table(name = "opinion_likes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OpinionLike {

    @EmbeddedId
    private OpinionLikeId id;

    @Column(name = "trial_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long trialId;

    @Column(name = "author_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long authorId;

    @Column(name = "first_liked_at", nullable = false, updatable = false, columnDefinition = "DATETIME")
    private LocalDateTime firstLikedAt;

    @Column(name = "liked_at", nullable = false, columnDefinition = "DATETIME")
    private LocalDateTime likedAt;

    @Column(name = "cancelled_at", columnDefinition = "DATETIME")
    private LocalDateTime cancelledAt;

    public OpinionLike(Long opinionId, Long likerId, Long trialId, Long authorId, LocalDateTime likedAt) {
        this.id = new OpinionLikeId(opinionId, likerId);
        this.trialId = trialId;
        this.authorId = authorId;
        this.firstLikedAt = likedAt;
        this.likedAt = likedAt;
    }

    public void cancel(LocalDateTime now) {
        this.cancelledAt = now;
    }

    public void reactivate(LocalDateTime now) {
        this.likedAt = now;
        this.cancelledAt = null;
    }
}
