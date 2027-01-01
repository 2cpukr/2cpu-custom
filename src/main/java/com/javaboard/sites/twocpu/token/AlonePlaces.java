package com.javaboard.sites.twocpu.token;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.stream.IntStream;

/** 장터의 단독 자리: 비어 있는 자리와, 다음에 예약하면 시작할 때. 기다리는 예약이 있으면 나는 자리는 그 예약의 것입니다. */
@Component
class AlonePlaces {

    private final MarketTopRepository tops;
    private final TokenSettings settings;

    AlonePlaces(MarketTopRepository tops, TokenSettings settings) {
        this.tops = tops;
        this.settings = settings;
    }

    /** 비어 있는 자리의 번호. 기간이 다 된 광고의 자리는 먼저 비웁니다. */
    Optional<Integer> free(Long boardId) {
        tops.endDue(Instant.now());
        var used = tops.findByBoardIdAndPlaceIsNotNull(boardId).stream().map(MarketTop::getPlace).toList();
        int places = places();
        return used.size() >= places ? Optional.empty()
                : IntStream.rangeClosed(1, places).boxed().filter(place -> !used.contains(place)).findFirst();
    }

    /** 지금 예약하면 시작할 때. 단독을 팔지 않거나, 예약하지 않고 바로 살 수 있으면 비어 있습니다. */
    Optional<Instant> next(Long boardId) {
        var now = Instant.now();
        int places = places();
        int waiting = tops.findByBoardIdAndWaitingTrueAndEndedAtIsNullOrderById(boardId).size();
        var ends = tops.findByBoardIdAndPlaceIsNotNull(boardId).stream().filter(top -> top.running(now)).map(MarketTop::getEndsAt).toList();
        return places == 0 || waiting == 0 && ends.size() < places ? Optional.empty()
                : Optional.of(TopShare.starts(ends, places, waiting + 1, now).getLast());
    }

    boolean reserved(Long boardId) {
        return !tops.findByBoardIdAndWaitingTrueAndEndedAtIsNullOrderById(boardId).isEmpty();
    }

    int places() {
        return TopShare.alonePlaces(settings.topSlots());
    }
}
