package com.umc.dopamine.global.security;

import com.umc.dopamine.global.exception.BusinessException;
import com.umc.dopamine.global.exception.ErrorCode;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * @LoginMember AuthMember 파라미터에 인터셉터가 검증해 둔 로그인 사용자를 넣는다.
 */
public class LoginMemberArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(LoginMember.class)
                && AuthMember.class.equals(parameter.getParameterType());
    }

    // 공개 경로에 @LoginMember 를 붙인 경우처럼 인증 정보가 없으면 401 로 막는다.
    @Override
    public AuthMember resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                      NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Object authMember = webRequest.getAttribute(AuthInterceptor.AUTH_MEMBER_ATTRIBUTE,
                RequestAttributes.SCOPE_REQUEST);
        if (authMember instanceof AuthMember member) {
            return member;
        }
        throw new BusinessException(ErrorCode.UNAUTHORIZED);
    }
}
