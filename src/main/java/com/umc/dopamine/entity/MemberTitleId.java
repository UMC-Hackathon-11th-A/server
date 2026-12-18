package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

/**
 * 회원과 칭호를 묶는 획득 이력의 복합 기본키이다.
 *
 * @author 최준혁
 */
@Embeddable
public record MemberTitleId(
        @Column(name = "member_id", columnDefinition = "BIGINT UNSIGNED") Long memberId,
        @Column(name = "title_id", columnDefinition = "BIGINT UNSIGNED") Long titleId
) implements Serializable {
}
