package com.umc.dopamine.global.exception;

import lombok.Getter;

/**
 * 서비스 계층에서 명세서에 정의된 오류를 던질 때 쓰는 예외.
 * 같은 오류 코드라도 상황별 메시지가 다르면 메시지를 직접 넘긴다.
 */
@Getter
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }
}
