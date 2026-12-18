package com.umc.dopamine.dto;

import java.util.List;

public record VoteResponse(Long trialId, Long myOptionId, long voteCount, List<Option> options) {

    public record Option(Long optionId, String label, long voteCount, double voteRatio) {
    }
}
