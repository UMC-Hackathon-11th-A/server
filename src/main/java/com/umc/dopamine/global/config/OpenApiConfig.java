package com.umc.dopamine.global.config;

import com.umc.dopamine.global.security.PublicPaths;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger 설정. 상단 Authorize 버튼으로 액세스 토큰을 넣을 수 있게 하고,
 * PublicPaths 에 없는 API 에만 자물쇠(인증 필요) 표시를 한다.
 */
@Configuration
public class OpenApiConfig {

    static final String BEARER_AUTH = "bearerAuth";

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("로그인 응답의 accessToken 값만 넣는다 (Bearer 접두어 제외).")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
    }

    // 공개 API 는 빈 보안 요구로 덮어써서 자물쇠를 없앤다.
    @Bean
    public OpenApiCustomizer publicPathsCustomizer() {
        return openApi -> {
            if (openApi.getPaths() == null) {
                return;
            }
            openApi.getPaths().forEach((path, pathItem) ->
                    pathItem.readOperationsMap().forEach((method, operation) -> {
                        if (PublicPaths.isPublic(method.name(), path)) {
                            operation.setSecurity(List.of());
                        }
                    }));
        };
    }
}
