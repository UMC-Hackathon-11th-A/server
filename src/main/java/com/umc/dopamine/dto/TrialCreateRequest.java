package com.umc.dopamine.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "재판 작성 요청", requiredProperties = {"options"}, example = """
        {
          "categoryId": 2,
          "title": "카톡 읽씹 3시간, 이별 사유 된다?",
          "body": "사귄 지 200일 된 애인이 제 카톡을 3시간째 읽고 답이 없어요.",
          "options": [
            { "label": "반대" },
            { "label": "찬성" }
          ]
        }
        """)
public record TrialCreateRequest(
        @Schema(description = "카테고리 번호", example = "2")
        Long categoryId,

        @Schema(description = "앞뒤 공백을 제외한 재판 질문", minLength = 2, maxLength = 40,
                example = "카톡 읽씹 3시간, 이별 사유 된다?")
        String title,

        @Schema(description = "앞뒤 공백을 제외한 본문", minLength = 1, maxLength = 2000,
                example = "ㅈㄱㄴ")
        String body,

        @ArraySchema(minItems = 2, maxItems = 2,
                arraySchema = @Schema(description = "선택지 2개를 받으며 배열 순서가 표시 순서가 된다."))
        List<OptionRequest> options
) {

    @Schema(description = "선택지")
    public record OptionRequest(
            @Schema(description = "선택지 이름, 1~80자, 같은 재판 안에서 중복 불가", example = "헤어질 만한 사유다")
            String label
    ) {
    }
}
