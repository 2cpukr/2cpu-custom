package com.javaboard.sites.twocpu.token;

import com.javaboard.dto.common.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 토큰 사기: 몇 개를 어떤 이름으로 보낼지. */
public class TokenBuyForm {

    @NotNull(message = "살 토큰을 고르세요.")
    private Integer tokens;

    @PlainText(message = "입금자 이름에 줄바꿈이나 제어 문자는 넣을 수 없습니다.")
    @NotBlank(message = "입금자 이름을 입력하세요.")
    @Size(max = TokenOrder.DEPOSITOR, message = "입금자 이름은 " + TokenOrder.DEPOSITOR + "자까지 쓸 수 있습니다.")
    private String depositor;

    public Integer getTokens() { return tokens; }
    public void setTokens(Integer tokens) { this.tokens = tokens; }
    public String getDepositor() { return depositor; }
    public void setDepositor(String depositor) { this.depositor = depositor == null ? null : depositor.strip(); }
}
