package com.umc.dopamine.global.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.ServletRequestPathUtils;

/**
 * 공개 경로(PublicPaths)를 뺀 모든 요청에서 액세스 토큰을 검증한다.
 * 검증에 실패하면 BusinessException 을 던지고, GlobalExceptionHandler 가 401 JSON 으로 바꾼다.
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    static final String AUTH_MEMBER_ATTRIBUTE = AuthInterceptor.class.getName() + ".AUTH_MEMBER";

    // @WebMvcTest 처럼 DB 빈이 없는 테스트에서도 공개 API 는 뜨도록, 인증이 필요할 때만 꺼내 쓴다.
    private final ObjectProvider<AccessTokenAuthenticator> authenticatorProvider;

    public AuthInterceptor(ObjectProvider<AccessTokenAuthenticator> authenticatorProvider) {
        this.authenticatorProvider = authenticatorProvider;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 사전 요청(OPTIONS)에는 토큰이 실리지 않으므로 통과시킨다.
        if (HttpMethod.OPTIONS.matches(request.getMethod())
                || PublicPaths.isPublic(request.getMethod(), requestPath(request))) {
            return true;
        }
        AuthMember authMember = authenticatorProvider.getObject()
                .authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
        request.setAttribute(AUTH_MEMBER_ATTRIBUTE, authMember);
        return true;
    }

    // 컨트롤러 매핑과 같은 기준(디코딩·정규화된 경로)으로 공개 여부를 판단한다.
    private PathContainer requestPath(HttpServletRequest request) {
        if (!ServletRequestPathUtils.hasParsedRequestPath(request)) {
            ServletRequestPathUtils.parseAndCache(request);
        }
        return ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication();
    }
}
