package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 서비스에 등록된 칭호 이름과 획득 조건 안내이다.
 *
 * @author 최준혁
 */
@Entity
@Table(name = "titles", uniqueConstraints = @UniqueConstraint(name = "uq_title_name", columnNames = "name"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Title {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "title_id", columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @Column(name = "name", nullable = false, length = 80)
    private String name;

    @Column(name = "condition_text", nullable = false, length = 500)
    private String conditionText;

    public Title(String name, String conditionText) {
        this.name = name;
        this.conditionText = conditionText;
    }

    public void updateConditionText(String conditionText) {
        this.conditionText = conditionText;
    }
}
