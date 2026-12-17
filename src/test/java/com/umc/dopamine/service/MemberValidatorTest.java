package com.umc.dopamine.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc.dopamine.global.config.NicknamePolicyProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class MemberValidatorTest {

    private final MemberValidator validator =
            new MemberValidator(new NicknamePolicyProperties(List.of("관리자", "Admin")));

    @ParameterizedTest
    @ValueSource(strings = {"dopa", "dopa01", "abcd1234", "1234"})
    void validLoginIds(String loginId) {
        assertThat(validator.isValidLoginId(loginId)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "abcde1234", "Dopa01", "dopa_01", "도파01", "dopa 1"})
    void invalidLoginIds(String loginId) {
        assertThat(validator.isValidLoginId(loginId)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"도파", "도파민러", "Dopa12", "가나다라마바사아자차"})
    void validNicknames(String nickname) {
        assertThat(validator.isValidNickname(nickname)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"도", "가나다라마바사아자차카", "도파!", "ㄱㄴ", "도파 민"})
    void invalidNicknames(String nickname) {
        assertThat(validator.isValidNickname(nickname)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"dopa1234", "dopa1234!", "A1b2c3d4", "abcdefghij1234567890"})
    void validPasswords(String password) {
        assertThat(validator.isValidPassword(password)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"dopa123", "abcdefghij12345678901", "abcdefgh", "12345678", "dopa 1234", "도파민1234a"})
    void invalidPasswords(String password) {
        assertThat(validator.isValidPassword(password)).isFalse();
    }

    @Test
    void forbiddenWordIsCheckedByContainsIgnoringCase() {
        assertThat(validator.containsForbiddenWord("진짜관리자")).isTrue();
        assertThat(validator.containsForbiddenWord("superADMIN")).isTrue();
        assertThat(validator.containsForbiddenWord("도파민러")).isFalse();
    }
}
