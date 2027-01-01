package com.javaboard.sites.twocpu.token;

import com.javaboard.repository.board.ArticleSummaryRepository;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.message.MessageService;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.service.system.JobLabel;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;

/** 기간이 다 된 장터 맨 위 광고를 끝내고, 난 자리에서 예약을 시작하고, 끝나기 하루 전에 쪽지로 알립니다. 광고는 하나씩 따로 처리합니다. */
@Component
class TopJobs {

    static final Duration BEFORE = Duration.ofDays(1);

    private final MarketTopRepository tops;
    private final MarketTops market;
    private final TopReservations reservations;
    private final AlonePlaces places;
    private final ArticleSummaryRepository articles;
    private final MemberLookup members;
    private final MessageService messages;
    private final DisplayTime displayTime;
    private final TransactionTemplate transaction;

    TopJobs(MarketTopRepository tops, MarketTops market, TopReservations reservations, AlonePlaces places, ArticleSummaryRepository articles, MemberLookup members, MessageService messages,
            DisplayTime displayTime, TransactionTemplate transaction) {
        this.tops = tops;
        this.market = market;
        this.reservations = reservations;
        this.places = places;
        this.articles = articles;
        this.members = members;
        this.messages = messages;
        this.displayTime = displayTime;
        this.transaction = transaction;
    }

    @JobLabel("장터 광고 끝내기와 알리기")
    @Scheduled(cron = "30 * * * * *")
    public void run() {
        market.endDue();
        reservations.startDue();
        var now = Instant.now();
        for (var top : tops.findByEndedAtIsNullOrderById()) {
            if (top.running(now) && !now.isBefore(top.getEndsAt().minus(BEFORE)) && !top.getEndsAt().equals(top.getToldUntil())) {
                transaction.executeWithoutResult(status -> tell(top.getId(), now));
            }
        }
    }

    private void tell(Long id, Instant now) {
        var userId = tops.findUserId(id).orElse(null);
        boolean here = members.lockMember(userId);
        tops.findLocked(id).filter(top -> top.running(now) && !top.getEndsAt().equals(top.getToldUntil())).ifPresent(top -> {
            top.told();
            if (here) {
                articles.findOnBoard(top.getBoardId(), top.getArticleId()).ifPresent(article -> messages.sendFromSite(userId, "장터 광고가 곧 끝납니다",
                        "\"" + article.getTitle() + "\" 광고가 " + displayTime.formatDayTime(top.getEndsAt())
                                + "에 끝납니다."
                                + (top.isAlone() && places.reserved(top.getBoardId()) ? " 다음 예약이 있어 늘릴 수 없습니다."
                                : "\n\n더 하려면 그 글에서 \"광고 늘리기\"를 눌러 주세요."), null));
            }
        });
    }
}
