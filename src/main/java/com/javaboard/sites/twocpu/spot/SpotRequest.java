package com.javaboard.sites.twocpu.spot;

import com.javaboard.dto.common.PlainText;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 파는 자리 더하기와 수정. */
public record SpotRequest(
        @NotNull(message = "배너 그룹을 고르세요.") Long groupId,
        @PlainText @NotBlank(message = "자리 이름을 입력하세요.")
        @Size(max = Spot.NAME, message = "자리 이름은 " + Spot.NAME + "자까지 쓸 수 있습니다.") String name,
        @NotNull(message = SpotRequest.SIZE) @Min(value = 1, message = SpotRequest.SIZE) @Max(value = 4000, message = SpotRequest.SIZE) Integer width,
        @NotNull(message = SpotRequest.SIZE) @Min(value = 1, message = SpotRequest.SIZE) @Max(value = 4000, message = SpotRequest.SIZE) Integer height,
        @NotNull(message = SpotRequest.WON) @Min(value = 1, message = SpotRequest.WON) @Max(value = 10_000_000, message = SpotRequest.WON) Integer weekWon,
        @NotNull(message = SpotRequest.SEATS) @Min(value = 1, message = SpotRequest.SEATS) @Max(value = 20, message = SpotRequest.SEATS) Integer seats,
        boolean open) {

    static final String SIZE = "그림 크기는 1~4000px로 적어 주세요.";
    static final String WON = "1주 값은 1~10,000,000원으로 적어 주세요.";
    static final String SEATS = "광고 수는 1~20개로 적어 주세요.";
}
