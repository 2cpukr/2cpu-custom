package com.javaboard.sites.twocpu.token;

import com.javaboard.controller.site.SitePage;
import com.javaboard.domain.board.Board;
import com.javaboard.dto.board.PostLinks;
import com.javaboard.exception.BusinessException;
import com.javaboard.security.DatabaseUserPrincipal;
import com.javaboard.service.board.BoardAccess;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Instant;

/** 판매자가 자기 장터 글을 맨 위에 1주 광고하거나, 1주 늘리거나, 예약하고 취소하는 화면({@code /my/tokens/top/<게시판>/<글>}). */
@SitePage
class TopController {

    private static final String PATH = TokenController.PATH + "/top/{code}/{id}";

    private final MarketTops market;
    private final TopReservations reservations;
    private final RunningTops running;
    private final TokenLedger ledger;
    private final TokenSettings settings;
    private final BoardAccess access;
    private final DisplayTime displayTime;

    TopController(MarketTops market, TopReservations reservations, RunningTops running, TokenLedger ledger, TokenSettings settings, BoardAccess access, DisplayTime displayTime) {
        this.market = market;
        this.reservations = reservations;
        this.running = running;
        this.ledger = ledger;
        this.settings = settings;
        this.access = access;
        this.displayTime = displayTime;
    }

    static String path(String boardCode, Long articleId) {
        return PATH.replace("{code}", boardCode).replace("{id}", articleId.toString());
    }

    /**
     * @param until     지금 광고의 끝(두 번 눌러도 한 번만 사게), 새 광고면 {@code null}
     * @param alone     늘리는 광고가 단독인지, 새 광고면 {@code null}
     * @param reserving 단독 자리가 찼으면 예약할 때
     * @param blocked   다음 예약이 있어 늘릴 수 없음
     */
    record View(String title, String period, Long until, Boolean alone, int single, int shared, int discount, Next reserving, boolean blocked,
                long balance, int singles, int shares, int slots) {

        /** 새 광고에서 단독을 고를 수 있게 보일지: 자리가 하나뿐이면 공유만 팝니다. */
        public boolean offersAlone() {
            return TopShare.alonePlaces(slots) > 0;
        }

        public boolean canAlone() {
            return balance >= single;
        }

        public int price() {
            return Boolean.TRUE.equals(alone) ? single : shared;
        }

        public boolean enough() {
            return balance >= price();
        }
    }

    /** 지금 예약하면 시작하는 때와 기간. */
    record Next(long at, String start, String period) {
    }

    /** 예약한 광고: 취소만 할 수 있습니다. */
    record Reserved(String title, String start, int tokens) {
    }

    @GetMapping(PATH)
    String form(@PathVariable String code, @PathVariable Long id, @AuthenticationPrincipal DatabaseUserPrincipal principal,
                Authentication authentication, Model model) {
        return show(access.openReadable(code, authentication), id, principal.getUserId(), model);
    }

    private String show(Board board, Long id, Long memberId, Model model) {
        model.addAttribute("board", board);
        model.addAttribute("id", id);
        model.addAttribute("postUrl", PostLinks.post(board.getCode(), id));
        var reserved = market.reserved(board, id, memberId);
        if (reserved.isPresent()) {
            model.addAttribute("reserved", new Reserved(reserved.get().title(),
                    running.reserved(board, id).map(displayTime::formatDayTime).orElse("자리가 나면"), reserved.get().tokens()));
            return "my/token-top";
        }
        var offer = market.offer(board, id, memberId);
        var count = running.count(board.getId());
        var next = offer.aloneFrom();
        model.addAttribute("top", new View(offer.title(), period(offer.from()), offer.alone() == null ? null : offer.from().toEpochMilli(), offer.alone(),
                settings.topWeek(), settings.topShared(), settings.topDiscount(),
                next == null ? null : new Next(next.toEpochMilli(), displayTime.formatDayTime(next), period(next)), offer.blocked(),
                ledger.balance(memberId), count.get(true), count.get(false), settings.topSlots()));
        model.addAttribute("selling", settings.selling());
        return "my/token-top";
    }

    private String period(Instant from) {
        return displayTime.formatDayTime(from) + " ~ " + displayTime.formatDayTime(from.plus(MarketTop.WEEK));
    }

    @PostMapping(PATH + "/cancel")
    String cancel(@PathVariable String code, @PathVariable Long id, @AuthenticationPrincipal DatabaseUserPrincipal principal,
                  Authentication authentication) {
        var board = access.openReadable(code, authentication);
        reservations.cancel(board, id, principal.getUserId());
        return "redirect:" + PostLinks.post(board.getCode(), id);
    }

    @PostMapping(PATH)
    String buy(@PathVariable String code, @PathVariable Long id, @RequestParam(required = false) Long until,
               @RequestParam(defaultValue = "false") boolean alone, @RequestParam(required = false) Long reserve,
               @AuthenticationPrincipal DatabaseUserPrincipal principal, Authentication authentication, Model model) {
        var board = access.openReadable(code, authentication);
        try {
            if (alone && reserve != null) {
                reservations.reserve(board, id, principal.getUserId(), Instant.ofEpochMilli(reserve));
            } else {
                market.buy(board, id, principal.getUserId(), alone, until);
            }
            return "redirect:" + PostLinks.post(board.getCode(), id);
        } catch (BusinessException refused) {
            model.addAttribute("refused", refused.getMessage());
            return show(board, id, principal.getUserId(), model);
        }
    }
}
