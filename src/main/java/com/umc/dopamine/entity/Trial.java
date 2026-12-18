package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 재판 글(trials) 테이블 엔티티. 컬럼 타입은 Notion "데이터베이스 설계"의 trials 정의를 따른다. */
@Entity
@Table(name = "trials")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Trial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "trial_id", columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "author_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long authorId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Category category;

    @Column(name = "title", nullable = false, length = 40)
    private String title;

    @Column(name = "body", nullable = false, length = 2000)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false,
            columnDefinition = "DATETIME DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime createdAt;

    // 상세를 열 때마다 1씩 올린다. 증가는 TrialRepository.incrementViewCount가 DB에서 한 번에 처리한다.
    @Column(name = "view_count", nullable = false, columnDefinition = "BIGINT UNSIGNED DEFAULT 0")
    private long viewCount;

    public Trial(Long authorId, Category category, String title, String body) {
        this.authorId = authorId;
        this.category = category;
        this.title = title;
        this.body = body;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
