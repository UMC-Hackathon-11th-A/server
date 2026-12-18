package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원이 칭호를 획득한 기록이다.
 *
 * @author 최준혁
 */
@Entity
@Table(name = "member_titles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberTitle {

    @EmbeddedId
    private MemberTitleId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_earned_member"))
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "title_id", insertable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_earned_title"))
    private Title title;

    @Column(name = "earned_at", nullable = false, updatable = false,
            columnDefinition = "DATETIME DEFAULT CURRENT_TIMESTAMP")
    private LocalDateTime earnedAt;

    public MemberTitle(Member member, Title title, LocalDateTime earnedAt) {
        this.id = new MemberTitleId(member.getId(), title.getId());
        this.member = member;
        this.title = title;
        this.earnedAt = earnedAt;
    }
}
