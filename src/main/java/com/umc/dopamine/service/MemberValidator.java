package com.umc.dopamine.service;

import com.umc.dopamine.global.config.NicknamePolicyProperties;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 아이디·비밀번호·닉네임 형식과 닉네임 금칙어 규칙을 한곳에서 검사한다.
 * 중복 확인 API 와 회원가입 API 가 같은 규칙을 쓰도록 공유한다.
 */
@Component
public class MemberValidator {

    // 영문 소문자와 숫자만, 4~8자
    private static final Pattern LOGIN_ID_PATTERN = Pattern.compile("^[a-z0-9]{4,8}$");
    // 한글(완성형)·영문·숫자만, 2~10자
    private static final Pattern NICKNAME_PATTERN = Pattern.compile("^[가-힣a-zA-Z0-9]{2,10}$");
    // 공백을 제외한 영문·숫자·특수문자(ASCII), 8~20자
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^[\\x21-\\x7E]{8,20}$");
    private static final Pattern HAS_LETTER = Pattern.compile("[A-Za-z]");
    private static final Pattern HAS_DIGIT = Pattern.compile("[0-9]");

    private final List<String> forbiddenWords;

    public MemberValidator(NicknamePolicyProperties nicknamePolicyProperties) {
        this.forbiddenWords = nicknamePolicyProperties.forbiddenWords().stream()
                .map(word -> word.toLowerCase(Locale.ROOT))
                .toList();
    }

    public boolean isValidLoginId(String loginId) {
        return loginId != null && LOGIN_ID_PATTERN.matcher(loginId).matches();
    }

    public boolean isValidNickname(String nickname) {
        return nickname != null && NICKNAME_PATTERN.matcher(nickname).matches();
    }

    public boolean isValidPassword(String password) {
        return password != null
                && PASSWORD_PATTERN.matcher(password).matches()
                && HAS_LETTER.matcher(password).find()
                && HAS_DIGIT.matcher(password).find();
    }

    // 영문 금칙어는 대소문자를 구분하지 않고, 닉네임 안에 포함되어 있으면 막는다.
    public boolean containsForbiddenWord(String nickname) {
        String lowerNickname = nickname.toLowerCase(Locale.ROOT);
        return forbiddenWords.stream().anyMatch(lowerNickname::contains);
    }
}
