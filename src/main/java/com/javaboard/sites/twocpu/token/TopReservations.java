package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.ArticleSummary;
import com.javaboard.domain.board.Board;
import com.javaboard.exception.BusinessException;
import com.javaboard.repository.board.ArticleSummaryRepository;
import com.javaboard.service.board.ArticleQueryService;
import com.javaboard.service.board.BoardAccess;
import com.javaboard.service.market.MarketBoardSkin;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.message.MessageService;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * 단독 자리가 다 찼을 때의 예약(사용자 결정 2027-01-01): 토큰을 먼저 내고, 자리가 나면 예약한 차례대로 저절로 시작합니다. 시작 전에는 모두
 * 돌려받고 취소할 수 있습니다. 한 사람에 하나이고, 예약이 있는 동안 지금 광고하는 사람은 늘릴 수 없습니다({@link MarketTops#buy}).
 */
@Service
public class TopReservations {

    private final MarketTopRepository tops;
    private final MarketTops market;
    private final AlonePlaces places;
    private final ArticleQueryService articles;
    private final ArticleSummaryRepository summaries;
    private final TokenSellers sellers;
    private final TokenLedger ledger;
    private final TokenSettings settings;
    private final MemberLookup members;
    private final MessageService messages;
    private final DisplayTime displayTime;
    private final TransactionTemplate transaction;

    TopReservations(MarketTopRepository tops, MarketTops market, AlonePlaces places, ArticleQueryService articles, ArticleSummaryRepository summaries,
                    TokenSellers sellers, TokenLedger ledger, TokenSettings settings, MemberLookup members, MessageService messages,
                    DisplayTime displayTime, TransactionTemplate transaction) {
        this.tops = tops;
        this.market = market;
        this.places = places;
        this.articles = articles;
        this.summaries = summaries;
        this.sellers = sellers;
        this.ledger = ledger;
        this.settings = settings;
        this.members = members;
        this.messages = messages;
        this.displayTime = displayTime;
        this.transaction = transaction;
    }

    /**
     * 다음에 나는 단독 자리를 예약합니다. 같은 글을 두 번 누른 것이면 아무것도 하지 않습니다.
     *
     * @param seen 화면에서 본 시작하는 때. 그사이 늦어졌으면 다시 묻게 거절합니다
     */
    @Transactional
    public void reserve(Board board, Long articleId, Long memberId, Instant seen) {
        market.require(board, articles.lock(board, articleId), memberId);
        members.hold(memberId);
        if (market.running(articleId).isPresent() || market.reservation(articleId).isPresent()) {
            return;
        }
        if (tops.existsByUserIdAndWaitingTrueAndEndedAtIsNull(memberId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "예약은 한 사람에 하나입니다.");
        }
        tops.findPlacesLocked(board.getId());
        var start = places.next(board.getId())
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "단독 자리가 났습니다. 예약하지 않고 바로 광고할 수 있습니다."));
        if (start.isAfter(seen.plusSeconds(60))) {
            throw new BusinessException(HttpStatus.CONFLICT, "시작하는 때가 바뀌었습니다. 다시 확인해 주세요.");
        }
        if (!ledger.change(memberId, -settings.topWeek(), board.getName() + " 광고 1주 예약(단독)")) {
            throw new BusinessException(HttpStatus.CONFLICT, "토큰이 모자랍니다.");
        }
        tops.save(MarketTop.reservation(board.getId(), articleId, memberId, settings.topWeek(), now()));
    }

    /** 시작하지 않은 예약을 취소하고 토큰을 모두 돌려줍니다. 이미 시작했거나 취소했으면 아무것도 하지 않습니다. */
    @Transactional
    public void cancel(Board board, Long articleId, Long memberId) {
        BoardAccess.require(articles.lock(board, articleId).isWrittenBy(memberId), "직접 쓴 글의 예약만 취소할 수 있습니다.");
        members.hold(memberId);
        market.reservation(articleId).flatMap(top -> tops.findLocked(top.getId())).filter(MarketTop::reserved)
                .ifPresent(top -> market.end(top.getId(), true));
    }

    /** 자리가 난 예약들을 시작합니다({@link TopJobs}). 광고할 수 없게 된 글이면 토큰을 돌려주고 다음 예약으로 넘어갑니다. */
    void startDue() {
        for (var boardId : tops.findBoardsWithReservations()) {
            for (var top : tops.findByBoardIdAndWaitingTrueAndEndedAtIsNullOrderById(boardId)) {
                transaction.executeWithoutResult(status -> startOrRefund(top.getId(), boardId, top.getUserId()));
            }
        }
    }

    private void startOrRefund(Long id, Long boardId, Long userId) {
        boolean here = members.lockMember(userId);
        var found = tops.findLocked(id).filter(MarketTop::reserved);
        var place = places.free(boardId);
        if (found.isEmpty() || place.isEmpty() && places.places() > 0) {
            return;
        }
        var top = found.get();
        var article = summaries.findOnBoard(boardId, top.getArticleId()).orElse(null);
        if (here && place.isPresent() && article != null && open(article, userId)) {
            top.begin(place.get(), now());
            messages.sendFromSite(userId, "예약한 장터 광고를 시작했습니다",
                    "\"" + article.getTitle() + "\" 광고가 " + displayTime.formatDayTime(top.getEndsAt()) + "까지 장터 맨 위에 보입니다.", null);
            return;
        }
        market.end(id, true);
        if (here) {
            messages.sendFromSite(userId, "장터 광고 예약을 취소했습니다", (article == null ? "" : "\"" + article.getTitle() + "\" ")
                    + "글을 광고할 수 없어 예약을 취소하고 토큰 %,d개를 돌려드렸습니다.".formatted(top.getTokens()), null);
        }
    }

    private boolean open(ArticleSummary article, Long userId) {
        return sellers.on(article.getBoard(), userId) && !MarketBoardSkin.status(article).closed() && !article.isSecret() && !article.isNotice();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS);
    }
}
