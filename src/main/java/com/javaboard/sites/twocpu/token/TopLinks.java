package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.ArticleHead;
import com.javaboard.domain.board.Board;
import com.javaboard.service.market.TradeLinks;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.stereotype.Component;

import java.util.List;

/** 판매자의 장터 글에서 "끌어 올리기" 옆의 "광고하기"·"광고 늘리기"·"광고 예약". */
@Component
class TopLinks implements TradeLinks {

    private final TokenSellers sellers;
    private final TokenSettings settings;
    private final RunningTops running;
    private final DisplayTime displayTime;

    TopLinks(TokenSellers sellers, TokenSettings settings, RunningTops running, DisplayTime displayTime) {
        this.sellers = sellers;
        this.settings = settings;
        this.running = running;
        this.displayTime = displayTime;
    }

    @Override
    public List<TradeLink> of(Board board, ArticleHead article) {
        if (article.isSecret() || article.isNotice() || !sellers.on(board, article.getAuthorId())) {
            return List.of();
        }
        var path = TopController.path(board.getCode(), article.getId());
        var reserved = running.reserved(board, article.getId());
        if (reserved.isPresent()) {
            return List.of(new TradeLink("광고 예약", path, displayTime.formatDayTime(reserved.get()) + "부터 단독 광고"));
        }
        if (settings.topWeek() == 0) {
            return List.of();
        }
        var until = running.until(article.getId());
        return List.of(new TradeLink(until.isPresent() ? "광고 늘리기" : "광고하기", path,
                until.map(end -> "광고 중, " + displayTime.formatDayTime(end) + "까지").orElse(null)));
    }
}
