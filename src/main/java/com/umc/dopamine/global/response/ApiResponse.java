package com.umc.dopamine.global.response;

import com.umc.dopamine.global.exception.ErrorCode;

/**
 * 모든 API 가 공통으로 쓰는 응답 형식.
 * 성공: {"success":true,"code":"OK","message":"요청이 성공했습니다.","data":{...}}
 * 실패: {"success":false,"code":"오류_코드","message":"한글 메시지","data":null}
 */
public record ApiResponse<T>(
        boolean success,
        String code,
        String message,
        T data
) {

    private static final String OK_CODE = "OK";
    private static final String OK_MESSAGE = "요청이 성공했습니다.";
    private static final String CREATED_CODE = "CREATED";

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, OK_CODE, OK_MESSAGE, data);
    }

    // 기본 성공 메시지 대신 API 별 메시지를 쓸 때 (예: 로그아웃)
    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, OK_CODE, message, data);
    }

    // 생성 API 는 API 마다 성공 메시지가 달라 메시지를 받는다.
    public static <T> ApiResponse<T> created(String message, T data) {
        return new ApiResponse<>(true, CREATED_CODE, message, data);
    }

    public static ApiResponse<Void> error(ErrorCode errorCode, String message) {
        return new ApiResponse<>(false, errorCode.getCode(), message, null);
    }
}
