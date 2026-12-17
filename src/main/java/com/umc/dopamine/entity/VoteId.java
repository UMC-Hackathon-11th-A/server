package com.umc.dopamine.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;

@Embeddable
public record VoteId(
        @Column(name = "trial_id") Long trialId,
        @Column(name = "voter_id") Long voterId
) implements Serializable {
}
