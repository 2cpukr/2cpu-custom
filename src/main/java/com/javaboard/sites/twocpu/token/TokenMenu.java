package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.MyPageMenu;
import org.springframework.stereotype.Component;

import java.util.List;

/** 마이페이지 메뉴의 "토큰": 판매자와, 판매자가 아니게 되었어도 토큰 내역이 있는 회원에게만. */
@Component
class TokenMenu implements MyPageMenu {

    static final String KEY = "tokens";

    private final TokenSellers sellers;
    private final TokenLedger ledger;

    TokenMenu(TokenSellers sellers, TokenLedger ledger) {
        this.sellers = sellers;
        this.ledger = ledger;
    }

    @Override
    public List<Item> items(Long memberId) {
        return sellers.anywhere(memberId) || ledger.has(memberId) ? List.of(new Item(KEY, TokenController.PATH, "토큰")) : List.of();
    }
}
