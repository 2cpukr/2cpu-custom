package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.ArticleHead;
import com.javaboard.domain.board.Board;
import com.javaboard.exception.BusinessException;
import com.javaboard.service.board.ArticleDeletingEvent;
import com.javaboard.service.board.ArticleQueryService;
import com.javaboard.service.board.ArticleSavedEvent;
import com.javaboard.service.board.BoardAccess;
import com.javaboard.service.market.MarketBoardSkin;
import com.javaboard.service.market.TradeClosedEvent;
import com.javaboard.service.member.MemberLookup;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * 장터 맨 위 광고(사용자 결정 2027-01-01): 판매자가 1주치 토큰을 내고 자기 글을 맨 위에 보입니다. 한 자리를 혼자 쓰는 단독과, 자리를
 * 나눠 돌아가며 보이고 값을 깎아 주는 공유 가운데 고릅니다({@link TopShare}). 완료·미판매로 끝내거나 스스로 지우면 광고도 끝나고 남은 기간은 돌려받지 않습니다. 관리자가 내리거나 글을
 * 지우면 남은 기간도 돌려받습니다. 끌어 올리면 광고는 새 글로 옮겨 갑니다. 글, 회원, 광고의 순서로 행을 잡습니다.
 */
@Service
public class MarketTops {

    private final MarketTopRepository tops;
    private final ArticleQueryService articles;
    private final TokenSellers sellers;
    private final TokenLedger ledger;
    private final TokenSettings settings;
    private final MemberLookup members;
    private final AlonePlaces places;

    MarketTops(MarketTopRepository tops, ArticleQueryService articles, TokenSellers sellers, TokenLedger ledger, TokenSettings settings,
               MemberLookup members, AlonePlaces places) {
        this.places = places;
        this.tops = tops;
        this.articles = articles;
        this.sellers = sellers;
        this.ledger = ledger;
        this.settings = settings;
        this.members = members;
    }

    /**
     * @param alone     이미 광고 중이라 늘리는 것이면 그 방법(단독인지), 새 광고면 {@code null}
     * @param aloneFrom 단독 자리가 다 찼으면 지금 예약할 때 시작하는 때
     * @param blocked   다음 예약이 있어 단독을 늘릴 수 없음
     */
    record Offer(String title, Boolean alone, Instant from, Instant until, Instant aloneFrom, boolean blocked) {
    }

    record Reserved(String title, int tokens) {
    }

    /** 직접 쓴 이 글의 시작하지 않은 예약. */
    @Transactional(readOnly = true)
    public Optional<Reserved> reserved(Board board, Long articleId, Long memberId) {
        var article = articles.head(board, articleId);
        return article.isWrittenBy(memberId) ? reservation(articleId).map(top -> new Reserved(article.getTitle(), top.getTokens())) : Optional.empty();
    }

    /** 이 글로 살 수 있는 1주. 살 수 없는 글이면 거절합니다. */
    @Transactional(readOnly = true)
    public Offer offer(Board board, Long articleId, Long memberId) {
        var article = articles.head(board, articleId);
        require(board, article, memberId);
        var running = running(articleId);
        var start = running.map(MarketTop::getEndsAt).orElseGet(MarketTops::now);
        return new Offer(article.getTitle(), running.map(MarketTop::isAlone).orElse(null), start, start.plus(MarketTop.WEEK),
                running.isPresent() ? null : places.next(board.getId()).orElse(null), running.isPresent() && blocked(running.get()));
    }

    /**
     * 1주를 사거나 늘립니다. 늘릴 때는 처음 고른 방법 그대로입니다.
     *
     * @param alone 새 광고를 단독으로
     * @param until 화면에서 본 지금 광고의 끝({@code null}이면 새 광고). 다르면 두 번 누른 것이라 아무것도 하지 않습니다
     */
    @Transactional
    public void buy(Board board, Long articleId, Long memberId, boolean alone, Long until) {
        var article = articles.lock(board, articleId);
        require(board, article, memberId);
        members.hold(memberId);
        var running = running(articleId).flatMap(top -> tops.findLocked(top.getId()));
        if (!Objects.equals(until, running.map(top -> top.getEndsAt().toEpochMilli()).orElse(null))) {
            return;
        }
        if (running.isPresent() && blocked(running.get())) {
            throw new BusinessException(HttpStatus.CONFLICT, "다음 예약이 있어 늘릴 수 없습니다.");
        }
        if (running.isEmpty() && reservation(articleId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 예약한 글입니다.");
        }
        boolean single = running.map(MarketTop::isAlone).orElse(alone);
        int price = single ? settings.topWeek() : settings.topShared();
        if (!ledger.change(memberId, -price, board.getName() + (running.isPresent() ? " 광고 1주 늘리기" : " 광고 1주") + (single ? "(단독)" : "(공유)"))) {
            throw new BusinessException(HttpStatus.CONFLICT, "토큰이 모자랍니다.");
        }
        if (running.isPresent()) {
            running.get().extend(price);
            return;
        }
        try {
            tops.saveAndFlush(new MarketTop(board.getId(), articleId, memberId, price, single ? place(board.getId()) : null, now()));
        } catch (DataIntegrityViolationException taken) {
            throw full();
        }
    }

    /** 단독 자리 하나. 예약한 사람이 있으면 나는 자리는 그 사람의 것입니다. */
    private int place(Long boardId) {
        return places.reserved(boardId) ? refuse() : places.free(boardId).orElseGet(MarketTops::refuse);
    }

    private static int refuse() {
        throw full();
    }

    private static BusinessException full() {
        return new BusinessException(HttpStatus.CONFLICT, "단독 자리가 찼습니다.");
    }

    private boolean blocked(MarketTop running) {
        return running.isAlone() && places.reserved(running.getBoardId());
    }

    /** 이 글의 아직 시작하지 않은 예약. */
    Optional<MarketTop> reservation(Long articleId) {
        return tops.findByArticleIdAndEndedAtIsNullOrderById(articleId).stream().filter(MarketTop::reserved).findFirst();
    }

    /** 기간이 다 됐지만 아직 끝내지 않은 것은 {@link TopJobs}가 끝냅니다. */
    Optional<MarketTop> running(Long articleId) {
        return tops.findByArticleIdAndEndedAtIsNullOrderById(articleId).stream().filter(top -> top.running(Instant.now())).findFirst();
    }

    private static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS);
    }

    void require(Board board, ArticleHead article, Long memberId) {
        BoardAccess.require(article.isWrittenBy(memberId), "직접 쓴 글만 광고할 수 있습니다.");
        BoardAccess.require(sellers.on(board, memberId), "판매자만 광고할 수 있습니다.");
        if (settings.topWeek() == 0) {
            throw new BusinessException(HttpStatus.CONFLICT, "지금은 광고를 받지 않습니다.");
        }
        if (MarketBoardSkin.status(article).closed() || article.isSecret() || article.isNotice()) {
            throw new BusinessException(HttpStatus.CONFLICT, "광고할 수 없는 글입니다.");
        }
    }

    /**
     * 기간이 다 되기 전에 광고를 끝냅니다. 시작하지 않은 예약은 늘 토큰을 모두 돌려줍니다. 이미 끝났으면 비어 있습니다.
     *
     * @param rest 남은 기간의 토큰을 돌려줌
     */
    @Transactional
    public Optional<Ended> end(Long id, boolean rest) {
        var owner = tops.findUserId(id);
        if (owner.isEmpty()) {
            return Optional.empty();
        }
        members.hold(owner.get());
        var now = Instant.now();
        return tops.findLocked(id).filter(top -> top.running(now) || top.reserved()).map(top -> {
            int refund = rest || top.isWaiting() ? TopShare.rest(top, now) : 0;
            top.end(now);
            if (refund > 0) {
                ledger.change(top.getUserId(), refund, top.isWaiting() ? "취소한 광고 예약의 토큰 돌려받음" : "내린 광고의 토큰 돌려받음");
            }
            return new Ended(top.getUserId(), refund);
        });
    }

    record Ended(Long userId, int refund) {
    }

    /** 기간이 다 된 광고를 끝냅니다. */
    @Transactional
    public void endDue() {
        tops.endDue(Instant.now());
    }

    private void endOf(Long articleId, boolean rest) {
        tops.findOpenIds(articleId).forEach(id -> end(id, rest));
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onTradeClosed(TradeClosedEvent event) {
        endOf(event.articleId(), false);
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onDeleting(ArticleDeletingEvent event) {
        endOf(event.articleId(), !event.byAuthor());
    }

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public void onRelisted(ArticleSavedEvent event) {
        if (event.created() && event.form().getStartedFrom() != null) {
            members.hold(event.memberId());
            tops.findByArticleIdAndEndedAtIsNullOrderById(event.form().getStartedFrom()).forEach(top -> tops.findLocked(top.getId())
                    .filter(locked -> locked.getEndedAt() == null).ifPresent(locked -> locked.moveTo(event.articleId())));
        }
    }
}
