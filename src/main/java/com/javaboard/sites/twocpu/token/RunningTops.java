package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.board.Board;
import com.javaboard.repository.common.EntityChanges;
import com.javaboard.service.board.TopPosts;
import com.javaboard.service.common.KeptValue;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** 지금 보이는 장터 맨 위 광고. 목록을 열 때마다 불리므로 기억해 두고, 광고가 바뀌면 다시 읽습니다. */
@Component
class RunningTops implements TopPosts {

    record Running(Long articleId, Long boardId, boolean alone, boolean waiting, Instant endsAt) {
    }

    private final MarketTopRepository tops;
    private final TokenSettings settings;
    private final KeptValue<List<Running>> kept;

    RunningTops(MarketTopRepository tops, TokenSettings settings, EntityChanges changes,
                @Value("${javaboard.board.settings-cache-ttl:60s}") Duration ttl) {
        this.tops = tops;
        this.settings = settings;
        this.kept = new KeptValue<>(ttl);
        changes.onChange(List.of(MarketTop.class), kept::clear);
    }

    @Override
    public List<Long> of(Board board) {
        var now = Instant.now();
        var by = on(board.getId(), now);
        return TopShare.shown(by.get(true), by.get(false), settings.topSlots(), now).stream().map(Running::articleId).toList();
    }

    /** 지금 이 장터의 광고 수: 단독({@code true})과 공유. */
    Map<Boolean, Integer> count(Long boardId) {
        var by = on(boardId, Instant.now());
        return Map.of(true, by.get(true).size(), false, by.get(false).size());
    }

    /** 이 글의 광고가 끝나는 때. 광고하지 않으면 비어 있습니다. */
    Optional<Instant> until(Long articleId) {
        var now = Instant.now();
        return all().stream().filter(top -> top.articleId().equals(articleId) && !top.waiting() && now.isBefore(top.endsAt())).map(Running::endsAt).findFirst();
    }

    /** 이 글이 예약한 단독 광고가 시작할 때. 앞 광고가 일찍 끝나면 앞당겨집니다. 예약이 없으면 비어 있습니다. */
    Optional<Instant> reserved(Board board, Long articleId) {
        var waiting = waiting(board.getId());
        for (int i = 0; i < waiting.size(); i++) {
            if (waiting.get(i).articleId().equals(articleId)) {
                return Optional.of(starts(board.getId(), i + 1, Instant.now()).getLast());
            }
        }
        return Optional.empty();
    }

    private List<Instant> starts(Long boardId, int count, Instant now) {
        var ends = on(boardId, now).get(true).stream().map(Running::endsAt).toList();
        return TopShare.starts(ends, Math.max(1, TopShare.alonePlaces(settings.topSlots())), count, now);
    }

    private List<Running> waiting(Long boardId) {
        return all().stream().filter(top -> top.boardId().equals(boardId) && top.waiting()).toList();
    }

    private Map<Boolean, List<Running>> on(Long boardId, Instant now) {
        return all().stream().filter(top -> top.boardId().equals(boardId) && !top.waiting() && now.isBefore(top.endsAt()))
                .collect(Collectors.partitioningBy(Running::alone));
    }

    private List<Running> all() {
        return kept.get(() -> tops.findByEndedAtIsNullOrderById().stream()
                .map(top -> new Running(top.getArticleId(), top.getBoardId(), top.isAlone(), top.isWaiting(), top.getEndsAt())).toList());
    }
}
