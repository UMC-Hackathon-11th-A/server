package com.umc.dopamine.global.config;

import com.umc.dopamine.global.security.AuthInterceptor;
import com.umc.dopamine.global.security.LoginMemberArgumentResolver;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 스프링 MVC 설정. 모든 요청에 인증 인터셉터를 걸고, 공개 경로는 인터셉터 안에서 PublicPaths 로 거른다.
 * CORS_ALLOWED_ORIGINS 가 있으면 그 Origin 에 한해 CORS 를 허용한다.
 * CorsProperties 는 @WebMvcTest 슬라이스에서도 함께 뜨도록 여기서 등록한다.
 */
@Configuration
@EnableConfigurationProperties(CorsProperties.class)
public class WebConfig implements WebMvcConfigurer {

    // 브라우저가 사전 요청(OPTIONS) 결과를 캐시하는 시간(초)
    static final long CORS_MAX_AGE_SECONDS = 3600;

    private final AuthInterceptor authInterceptor;
    private final CorsProperties corsProperties;

    public WebConfig(AuthInterceptor authInterceptor, CorsProperties corsProperties) {
        this.authInterceptor = authInterceptor;
        this.corsProperties = corsProperties;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/**");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new LoginMemberArgumentResolver());
    }

    // 사전 요청은 토큰 없이 오므로 AuthInterceptor 가 OPTIONS 를 통과시킨다.
    // 로그인·재발급 쿠키를 주고받아야 해서 자격 증명을 허용하고, 그래서 Origin 은 정확한 값만 받는다.
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (!corsProperties.enabled()) {
            return;
        }
        registry.addMapping("/**")
                .allowedOrigins(corsProperties.origins().toArray(String[]::new))
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE)
                .allowCredentials(true)
                .maxAge(CORS_MAX_AGE_SECONDS);
    }
}
