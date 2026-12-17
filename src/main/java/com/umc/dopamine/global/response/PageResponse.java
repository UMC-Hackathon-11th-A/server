package com.umc.dopamine.global.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** API 명세서 공통 페이징 응답 */
@Schema(description = "페이징 응답")
public record PageResponse<T>(
        @Schema(description = "현재 페이지의 항목")
        List<T> content,

        @Schema(description = "현재 페이지(0부터 시작)", example = "0")
        int page,

        @Schema(description = "페이지 크기", example = "20")
        int size,

        @Schema(description = "전체 항목 수", example = "96")
        long totalElements,

        @Schema(description = "다음 페이지 여부", example = "true")
        boolean hasNext
) {

    public static <T> PageResponse<T> of(List<T> allItems, int page, int size) {
        long total = allItems.size();
        int from = (int) Math.min((long) page * size, total);
        int to = (int) Math.min((long) from + size, total);
        return new PageResponse<>(List.copyOf(allItems.subList(from, to)), page, size, total, to < total);
    }
}
