package com.umc.dopamine.global.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * API 명세서의 오류 코드 목록.
 * 도메인별 오류 코드는 담당자가 이 enum 에 추가해서 사용한다.
 */
@Getter
public enum ErrorCode {

    // 공통
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요."),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다."),

    // 카테고리·재판
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, "올바르지 않은 커서입니다."),
    INVALID_SORT(HttpStatus.BAD_REQUEST, "정렬 기준이 올바르지 않습니다."),
    TRIAL_OPTIONS_INVALID(HttpStatus.BAD_REQUEST, "선택지는 이름이 서로 다른 2개여야 합니다."),
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "카테고리를 찾을 수 없습니다."),
    TRIAL_NOT_FOUND(HttpStatus.NOT_FOUND, "재판을 찾을 수 없습니다."),
    OPTION_NOT_IN_TRIAL(HttpStatus.BAD_REQUEST, "이 재판의 선택지가 아닙니다."),
    ALREADY_VOTED(HttpStatus.CONFLICT, "이미 투표한 재판입니다."),
    VOTE_REQUIRED(HttpStatus.FORBIDDEN, "투표한 뒤에 의견을 쓸 수 있습니다."),
    OPINION_NOT_FOUND(HttpStatus.NOT_FOUND, "의견을 찾을 수 없습니다."),
    SELF_LIKE_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "내 의견에는 좋아요를 누를 수 없습니다."),

    // 회원·인증
    PASSWORD_SAME_AS_LOGIN_ID(HttpStatus.BAD_REQUEST, "비밀번호는 아이디와 달라야 합니다."),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "비밀번호 확인이 일치하지 않습니다."),
    NICKNAME_FORBIDDEN_WORD(HttpStatus.BAD_REQUEST, "사용할 수 없는 닉네임입니다."),
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "아이디 또는 비밀번호가 올바르지 않습니다."),
    LOGIN_ID_DUPLICATED(HttpStatus.CONFLICT, "이미 사용 중인 아이디입니다."),
    NICKNAME_DUPLICATED(HttpStatus.CONFLICT, "이미 사용 중인 닉네임입니다."),
    TITLE_NOT_FOUND(HttpStatus.NOT_FOUND, "칭호를 찾을 수 없습니다."),
    TITLE_NOT_EARNED(HttpStatus.FORBIDDEN, "획득하지 않은 칭호입니다."),
    LOGIN_LOCKED(HttpStatus.TOO_MANY_REQUESTS, "로그인 시도가 너무 많습니다. 1분 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    // 응답의 code 값은 enum 이름을 그대로 쓴다.
    public String getCode() {
        return name();
    }
}
