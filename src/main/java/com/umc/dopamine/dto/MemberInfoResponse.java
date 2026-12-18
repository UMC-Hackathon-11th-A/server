package com.umc.dopamine.dto;

public record MemberInfoResponse(Long memberId, String loginId, String nickname, FeaturedTitle featuredTitle) {
    public record FeaturedTitle(Long titleId, String name) {
    }
}
