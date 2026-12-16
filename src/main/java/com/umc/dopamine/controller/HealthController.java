package com.umc.dopamine.controller;

import com.umc.dopamine.dto.HealthResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Health", description = "서버 상태 확인 API")
@RestController
@RequestMapping("/api/health")
public class HealthController {

    @Operation(summary = "헬스 체크", description = "서버가 요청을 처리할 수 있으면 200과 UP 상태를 반환한다.")
    @GetMapping
    public HealthResponse getHealth() {
        return HealthResponse.up();
    }
}
