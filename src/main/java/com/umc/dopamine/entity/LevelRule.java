package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Persistable;

/**
 * 누적 좋아요 수에 따른 레벨과 계급 기준이다.
 *
 * @author 최준혁
 */
@Entity
@Table(name = "level_rules", uniqueConstraints = @UniqueConstraint(name = "uq_level_threshold", columnNames = "min_likes"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LevelRule implements Persistable<Integer> {

    @Id
    @Column(name = "level_no", columnDefinition = "INT UNSIGNED")
    private Integer levelNo;

    @Column(name = "min_likes", nullable = false, columnDefinition = "INT UNSIGNED")
    private int minLikes;

    @Column(name = "rank_name", nullable = false, length = 80)
    private String rankName;

    @Transient
    @Getter(AccessLevel.NONE)
    private boolean newEntity = true;

    public LevelRule(int levelNo, int minLikes, String rankName) {
        this.levelNo = levelNo;
        this.minLikes = minLikes;
        this.rankName = rankName;
    }

    @Override
    public Integer getId() {
        return levelNo;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    @PostLoad
    @PostPersist
    void markPersisted() {
        newEntity = false;
    }
}
