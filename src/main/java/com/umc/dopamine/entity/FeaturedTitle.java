package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원이 획득한 칭호 중 프로필에 표시할 대표 칭호이다.
 *
 * @author 최준혁
 */
@Entity
@Table(name = "featured_titles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FeaturedTitle {

    @Id
    @Column(name = "member_id", columnDefinition = "BIGINT UNSIGNED")
    private Long memberId;

    @Column(name = "title_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Long titleId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumns(value = {
            @JoinColumn(name = "member_id", referencedColumnName = "member_id", insertable = false, updatable = false),
            @JoinColumn(name = "title_id", referencedColumnName = "title_id", insertable = false, updatable = false)
    }, foreignKey = @ForeignKey(name = "fk_featured_earned"))
    private MemberTitle earnedTitle;

    public FeaturedTitle(MemberTitle earnedTitle) {
        this.memberId = earnedTitle.getId().memberId();
        this.titleId = earnedTitle.getId().titleId();
        this.earnedTitle = earnedTitle;
    }

    public void changeTitle(MemberTitle earnedTitle) {
        this.titleId = earnedTitle.getId().titleId();
        this.earnedTitle = earnedTitle;
    }
}
