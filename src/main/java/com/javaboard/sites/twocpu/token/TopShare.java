package com.javaboard.sites.twocpu.token;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import java.util.stream.Stream;

/**
 * 장터 맨 위의 자리 나누기(사용자 결정 2027-01-01): 단독은 한 자리씩 늘 보이고, 공유는 남은 자리에서 모두 같은 만큼 돌아가며 보입니다.
 * 한 자리는 늘 공유의 것이라 단독은 {@code 자리 - 1}개까지입니다.
 */
final class TopShare {

    private static final long TURN_SECONDS = 60;

    private TopShare() {
    }

    /** 단독으로 팔 수 있는 자리 수. */
    static int alonePlaces(int slots) {
        return slots - 1;
    }

    /** 지금 보일 것: 단독 모두, 그다음 공유 가운데 차례가 된 것. */
    static <T> List<T> shown(List<T> alone, List<T> shared, int slots, Instant now) {
        return Stream.concat(turn(alone, alone.size(), now), turn(shared, Math.max(1, slots - alone.size()), now)).toList();
    }

    /** 1분마다 하나씩 밀리므로 n개면 n분마다 저마다 {@code places}분씩 보이고 맨 앞에도 한 번씩 섭니다. */
    private static <T> Stream<T> turn(List<T> all, int places, Instant now) {
        if (all.isEmpty()) {
            return Stream.empty();
        }
        int first = (int) (now.getEpochSecond() / TURN_SECONDS % all.size());
        return Stream.concat(all.subList(first, all.size()).stream(), all.subList(0, first).stream()).limit(places);
    }

    /**
     * 예약들이 시작할 때: 먼저 끝나는 자리부터 예약한 차례대로 하나씩 이어 받고, 그 자리는 1주 뒤에 다시 납니다.
     *
     * @param ends   지금 단독 광고들이 끝나는 때
     * @param places 단독으로 파는 자리 수(1 이상)
     * @param count  예약 수
     */
    static List<Instant> starts(List<Instant> ends, int places, int count, Instant now) {
        var free = new PriorityQueue<Instant>();
        // 자리를 줄여 단독이 자리보다 많으면 먼저 끝나는 것들의 자리는 나지 않습니다.
        ends.stream().sorted().skip(Math.max(0, ends.size() - places)).forEach(free::add);
        while (free.size() < places) {
            free.add(now);
        }
        var starts = new ArrayList<Instant>();
        for (int i = 0; i < count; i++) {
            var start = free.remove();
            starts.add(start);
            free.add(start.plus(MarketTop.WEEK));
        }
        return starts;
    }

    /** 공유 1주의 토큰: 남는 끝수는 판매자에게 유리하게 내리되 한 개는 받습니다. */
    static int sharedPrice(int week, int discountPercent) {
        return (int) Math.max(1, (long) week * (100 - discountPercent) / 100);
    }

    /** 관리자가 내릴 때 돌려줄, 남은 기간의 토큰. 끝수는 올리고, 시작하지 않은 예약은 모두입니다. */
    static int rest(MarketTop top, Instant now) {
        if (top.isWaiting()) {
            return top.getTokens();
        }
        long left = Duration.between(now, top.getEndsAt()).toMillis();
        long whole = Duration.between(top.getStartsAt(), top.getEndsAt()).toMillis();
        return left <= 0 ? 0 : (int) Math.min(top.getTokens(), Math.ceilDiv(top.getTokens() * left, whole));
    }
}
