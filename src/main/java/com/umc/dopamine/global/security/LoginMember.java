package com.umc.dopamine.global.security;

import io.swagger.v3.oas.annotations.Parameter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 보호 API 컨트롤러 파라미터에 붙이면 현재 로그인 사용자(AuthMember)를 넣어 준다.
 * 예: public ApiResponse<...> myApi(@LoginMember AuthMember loginMember)
 * Swagger 에는 요청 파라미터로 보이지 않게 숨긴다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Parameter(hidden = true)
public @interface LoginMember {
}
