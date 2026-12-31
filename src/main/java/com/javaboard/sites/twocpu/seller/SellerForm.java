package com.javaboard.sites.twocpu.seller;

import com.javaboard.dto.common.PlainText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 판매자 신청: 파는 물건. */
public class SellerForm {

    @PlainText(message = "파는 물건에 줄바꿈이나 제어 문자는 넣을 수 없습니다.")
    @NotBlank(message = "파는 물건을 입력하세요.")
    @Size(max = SellerRequest.GOODS, message = "파는 물건은 " + SellerRequest.GOODS + "자까지 쓸 수 있습니다.")
    private String goods;

    public String getGoods() { return goods; }
    public void setGoods(String goods) { this.goods = goods == null ? null : goods.strip(); }
}
