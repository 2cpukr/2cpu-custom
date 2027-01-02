package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.Board;
import com.javaboard.dto.point.WriteCost;
import com.javaboard.service.board.ArticleSavedEvent;
import com.javaboard.service.point.WritePayment;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * 판매자가 장터에 글을 쓰거나 끌어 올릴 때: 토큰이 글값만큼 있으면 토큰, 모자라면 나누지 않고 전부 포인트(사용자 결정 2026-12-31).
 * 웹과 앱이 같습니다.
 */
@Component
class TokenPayment implements WritePayment {

    private final TokenSellers sellers;
    private final TokenLedger ledger;
    private final TokenSettings settings;

    TokenPayment(TokenSellers sellers, TokenLedger ledger, TokenSettings settings) {
        this.sellers = sellers;
        this.ledger = ledger;
        this.settings = settings;
    }

    @Override
    public boolean pays(ArticleSavedEvent event, int price) {
        var board = event.board();
        return sellers.on(board, event.memberId()) && ledger.change(event.memberId(), -settings.perPost(),
                board.getName() + (event.form().getStartedFrom() == null ? " 글쓰기" : " 끌어 올리기"));
    }

    @Override
    public Optional<WriteCost> note(Board board, Long memberId, int price) {
        if (!sellers.on(board, memberId)) {
            return Optional.empty();
        }
        long balance = ledger.balance(memberId);
        int tokens = settings.perPost();
        if (balance >= tokens) {
            return Optional.of(new WriteCost("", "토큰 %,d개".formatted(tokens), "를 씁니다. 남은 토큰 %,d개".formatted(balance), null, null));
        }
        return Optional.of(new WriteCost(balance == 0 ? "토큰이 없어 " : "토큰이 모자라 ", "포인트 %,d점".formatted(price), "을 씁니다.",
                settings.selling() ? "토큰 사기" : null, TokenController.BUY));
    }

    @Override
    public boolean covers(Board board, Long memberId, int price) {
        return sellers.on(board, memberId) && ledger.balance(memberId) >= settings.perPost();
    }

    /** 토큰도 포인트도 모자란 판매자에게 쓰기 전에 하는 말. 사라고 권하지 않습니다(사용자 결정 2027-01-02). */
    @Override
    public Optional<Means> means(Board board, Long memberId, int price) {
        return sellers.on(board, memberId) ? Optional.of(new Means("토큰 %,d개나".formatted(settings.perPost()),
                "토큰 %,d개".formatted(ledger.balance(memberId)))) : Optional.empty();
    }
}
