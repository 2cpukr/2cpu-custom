package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.ArticleSummary;
import com.javaboard.dto.board.PostLinks;
import com.javaboard.repository.board.ArticleSummaryRepository;
import com.javaboard.service.member.MemberDisplayNames;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

/** 관리자 "장터 토큰"의 "지금 광고". 회원의 닉네임은 가립니다. */
@Component
class TopAdminView {

    private final MarketTopRepository tops;
    private final ArticleSummaryRepository articles;
    private final MemberDisplayNames names;
    private final DisplayTime displayTime;
    private final RunningTops shown;

    TopAdminView(MarketTopRepository tops, ArticleSummaryRepository articles, MemberDisplayNames names, DisplayTime displayTime, RunningTops shown) {
        this.shown = shown;
        this.tops = tops;
        this.articles = articles;
        this.names = names;
        this.displayTime = displayTime;
    }

    /** @param rest 지금 내리면 돌려줄, 남은 기간의 토큰(예약이면 모두) */
    record Row(Long id, String title, String url, String member, String way, String period, int tokens, int rest) {
    }

    @Transactional(readOnly = true)
    public List<Row> rows() {
        var now = Instant.now();
        var running = tops.findByEndedAtIsNullOrderById().stream().filter(top -> top.running(now) || top.reserved()).toList();
        if (running.isEmpty()) {
            return List.of();
        }
        var posts = articles.findOnBoards(running.stream().map(MarketTop::getBoardId).collect(Collectors.toSet()),
                running.stream().map(MarketTop::getArticleId).toList()).stream().collect(Collectors.toMap(ArticleSummary::getId, post -> post));
        var members = names.of(running.stream().map(MarketTop::getUserId).collect(Collectors.toSet()));
        return running.stream().filter(top -> posts.containsKey(top.getArticleId())).map(top -> {
            var post = posts.get(top.getArticleId());
            return new Row(top.getId(), post.getTitle(), PostLinks.post(post.getBoard().getCode(), post.getId()),
                    MemberDisplayNames.maskedNameOf(members, top.getUserId()),
                    top.isWaiting() ? "단독 예약" : top.isAlone() ? "단독" : "공유", period(top, post), top.getTokens(), TopShare.rest(top, now));
        }).toList();
    }

    private String period(MarketTop top, ArticleSummary post) {
        return top.isWaiting() ? shown.reserved(post.getBoard(), post.getId()).map(start -> day(start) + "부터").orElse("")
                : day(top.getStartsAt()) + " ~ " + day(top.getEndsAt());
    }

    private String day(Instant time) {
        return displayTime.formatDayTime(time).replaceFirst(" .*$", "");
    }
}
