package com.umc.dopamine.global.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 닉네임 금칙어 설정(application.yaml 의 member.nickname.forbidden-words).
 */
@ConfigurationProperties(prefix = "member.nickname")
public record NicknamePolicyProperties(List<String> forbiddenWords) {

    // TODO: 금칙어 목록은 1번 담당자가 확정하면 교체한다. 지금은 임시 값이다.
    private static final List<String> DEFAULT_FORBIDDEN_WORDS = List.of("관리자", "운영자", "admin");

    public NicknamePolicyProperties {
        forbiddenWords = forbiddenWords != null ? List.copyOf(forbiddenWords) : DEFAULT_FORBIDDEN_WORDS;
    }
}
