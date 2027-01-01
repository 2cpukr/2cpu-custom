package com.javaboard.sites.twocpu.token;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** 장터 맨 위의 자리 나누기: 단독은 늘, 공유는 고르게 돌아가며 보이고, 공유의 값과 내릴 때 돌려줄 토큰. */
class TopShareTest {

    private static final Instant START = Instant.parse("2027-01-01T00:00:00Z");

    @Test
    void sharedOnesAreShownAsLongAsEachOther() {
        for (int count = 1; count <= 7; count++) {
            var shared = IntStream.range(0, count).boxed().toList();
            var times = new HashMap<Integer, Integer>();
            for (int minute = 0; minute < count * 10; minute++) {
                var shown = TopShare.shown(List.of(100), shared, 3, START.plusSeconds(minute * 60L + 30));
                assertThat(shown).hasSize(1 + Math.min(2, count)).doesNotHaveDuplicates().startsWith(100);
                shown.stream().skip(1).forEach(each -> times.merge(each, 1, Integer::sum));
            }
            assertThat(times.values()).as("%d ads", count).hasSize(count).containsOnly(10 * Math.min(2, count));
        }
    }

    @Test
    void sharedOnesTakeTheWholeWhenNobodyIsAlone() {
        assertThat(TopShare.shown(List.of(), List.of(1, 2, 3, 4), 3, START)).hasSize(3);
        assertThat(TopShare.shown(List.of(), List.of(), 3, START)).isEmpty();
    }

    @Test
    void onePlaceIsAlwaysLeftToShare() {
        assertThat(TopShare.alonePlaces(3)).isEqualTo(2);
        assertThat(TopShare.alonePlaces(1)).isZero();
        assertThat(TopShare.shown(List.of(1, 2, 3), List.of(9), 2, START)).as("fewer places than were sold").containsExactlyInAnyOrder(1, 2, 3, 9);
    }

    @Test
    void theSharedPriceIsRoundedDownToOneAtLeast() {
        assertThat(TopShare.sharedPrice(5, 20)).isEqualTo(4);
        assertThat(TopShare.sharedPrice(5, 30)).as("3.5").isEqualTo(3);
        assertThat(TopShare.sharedPrice(5, 0)).isEqualTo(5);
        assertThat(TopShare.sharedPrice(1, 90)).isEqualTo(1);
        assertThat(TopShare.sharedPrice(TokenSettings.MOST_TOKENS, 20)).isEqualTo(40_000_000);
    }

    @Test
    void reservationsTakeThePlacesInTheOrderTheyComeFree() {
        var day = Duration.ofDays(1);
        var ends = List.of(START.plus(day.multipliedBy(5)), START.plus(day.multipliedBy(2)));
        assertThat(TopShare.starts(ends, 2, 3, START)).containsExactly(START.plus(day.multipliedBy(2)), START.plus(day.multipliedBy(5)), START.plus(day.multipliedBy(9)));
        assertThat(TopShare.starts(ends, 1, 1, START)).as("one place fewer than are running").containsExactly(START.plus(day.multipliedBy(5)));
        assertThat(TopShare.starts(List.of(), 1, 2, START)).containsExactly(START, START.plus(MarketTop.WEEK));
    }

    @Test
    void theDaysLeftAreGivenBackRoundedUp() {
        var top = new MarketTop(1L, 1L, 1L, 5, null, START);
        assertThat(TopShare.rest(top, START)).isEqualTo(5);
        assertThat(TopShare.rest(top, START.plus(Duration.ofDays(2)))).as("3.57").isEqualTo(4);
        assertThat(TopShare.rest(top, START.plus(Duration.ofDays(7)))).isZero();
        assertThat(TopShare.rest(top, START.plus(Duration.ofDays(9)))).isZero();
        assertThat(TopShare.rest(MarketTop.reservation(1L, 1L, 1L, 5, START), START.plus(Duration.ofDays(9)))).as("not begun").isEqualTo(5);
    }
}
