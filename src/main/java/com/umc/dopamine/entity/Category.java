package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 카테고리(categories) 테이블 엔티티. 재판 글에 쓰는 고정 카테고리를 담는다. */
@Entity
@Table(name = "categories")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "category_id", columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "name", nullable = false, unique = true, length = 80)
    private String name;

    /**
     * 기존 DB에는 설명을 채운 뒤 초기화 코드에서 NOT NULL을 적용한다.
     *
     * @author 최준혁
     */
    @Column(name = "description", length = 255)
    private String description;

    public Category(String name, String description) {
        this.name = name;
        this.description = description;
    }
}
