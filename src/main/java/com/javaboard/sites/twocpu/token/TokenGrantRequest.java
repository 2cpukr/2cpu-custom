package com.javaboard.sites.twocpu.token;

import com.javaboard.dto.common.PlainText;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 관리자가 회원 한 명에게 토큰을 주거나(양수) 뺌(음수, 환불할 때). 사유는 회원의 토큰 내역에 보입니다. */
record TokenGrantRequest(
        @NotBlank(message = "닉네임을 입력하세요.") String nickname,
        @NotNull(message = "토큰을 입력하세요.") @Min(value = -TokenSettings.MOST_TOKENS, message = RANGE)
        @Max(value = TokenSettings.MOST_TOKENS, message = RANGE) Integer tokens,
        @PlainText(message = "사유에 줄바꿈이나 제어 문자는 넣을 수 없습니다.")
        @NotBlank(message = "사유를 입력하세요.") @Size(max = 100, message = "사유는 100자 이하로 입력하세요.") String reason) {

    private static final String RANGE = "토큰은 1~10,000개 사이여야 합니다.";
}
