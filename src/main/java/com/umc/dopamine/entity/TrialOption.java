package com.umc.dopamine.entity;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 재판 선택지(trial_options) 테이블 엔티티. 재판별로 선택지 이름과 표시 순서를 저장한다. */
@Entity
@Table(
        name = "trial_options",
        check = @CheckConstraint(name = TrialOption.ORDER_CHECK_NAME, constraint = TrialOption.ORDER_CHECK),
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"trial_id", "option_id"}),
                @UniqueConstraint(columnNames = {"trial_id", "display_order"})
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TrialOption {

    public static final int MAX_PER_TRIAL = 4;
    public static final String ORDER_CHECK_NAME = "ck_trial_option_order_range";
    public static final String ORDER_CHECK = "display_order BETWEEN 1 AND " + MAX_PER_TRIAL;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "option_id", columnDefinition = "BIGINT UNSIGNED")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "trial_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
    private Trial trial;

    @Column(name = "label", nullable = false, length = 80)
    private String label;

    @Column(name = "display_order", nullable = false, columnDefinition = "INT UNSIGNED")
    private int displayOrder;

    public TrialOption(Trial trial, String label, int displayOrder) {
        this.trial = trial;
        this.label = label;
        this.displayOrder = displayOrder;
    }
}
