package com.javaboard.sites.twocpu.token;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 안 맞은 입금을 이을 신청과 넣을 토큰. */
record TokenAssignRequest(
        @NotNull(message = "신청을 고르세요.") Long orderId,
        @NotNull(message = "넣을 토큰을 입력하세요.") @Min(value = 1, message = RANGE)
        @Max(value = TokenSettings.MOST_TOKENS, message = RANGE) Integer tokens) {

    private static final String RANGE = "토큰은 1~10,000개 사이여야 합니다.";
}
