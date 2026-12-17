package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

/** 의견 좋아요의 복합 기본키: 의견 번호 + 좋아요를 누른 회원 번호 */
@Embeddable
public record OpinionLikeId(
        @Column(name = "opinion_id", columnDefinition = "BIGINT UNSIGNED") Long opinionId,
        @Column(name = "liker_id", columnDefinition = "BIGINT UNSIGNED") Long likerId
) implements Serializable {
}
