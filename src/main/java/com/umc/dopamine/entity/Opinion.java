package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 의견(opinions) 테이블 엔티티. 원댓글과 한 단계의 답글을 함께 저장한다. */
@Entity
@Table(name = "opinions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Opinion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "opinion_id", columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "trial_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long trialId;

    @Column(name = "author_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long authorId;

    // 답글이면 같은 재판의 원댓글 번호, 원댓글이면 null. 답글의 답글은 서비스에서 막는다.
    @Column(name = "parent_opinion_id", columnDefinition = "BIGINT UNSIGNED")
    private Long parentOpinionId;

    @Column(name = "body", nullable = false, length = 300)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false,
            columnDefinition = "DATETIME DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime createdAt;

    @Column(name = "edited_at", columnDefinition = "DATETIME")
    private LocalDateTime editedAt;

    @Column(name = "deleted_at", columnDefinition = "DATETIME")
    private LocalDateTime deletedAt;

    public Opinion(Long trialId, Long authorId, String body) {
        this(trialId, authorId, body, null);
    }

    public Opinion(Long trialId, Long authorId, String body, LocalDateTime createdAt) {
        this(trialId, authorId, null, body, createdAt);
    }

    public Opinion(Long trialId, Long authorId, Long parentOpinionId, String body, LocalDateTime createdAt) {
        this.trialId = trialId;
        this.authorId = authorId;
        this.parentOpinionId = parentOpinionId;
        this.body = body;
        this.createdAt = createdAt;
    }

    public boolean isReply() {
        return parentOpinionId != null;
    }

    public void edit(String body, LocalDateTime now) {
        this.body = body;
        this.editedAt = now;
    }

    public void delete(LocalDateTime now) {
        this.deletedAt = now;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
