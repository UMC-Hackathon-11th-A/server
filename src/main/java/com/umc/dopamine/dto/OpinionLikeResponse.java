package com.umc.dopamine.dto;

public record OpinionLikeResponse(Long opinionId, int likeCount, boolean liked) {
}
