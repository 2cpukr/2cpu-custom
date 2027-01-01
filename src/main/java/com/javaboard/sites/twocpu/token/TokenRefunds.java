package com.javaboard.sites.twocpu.token;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 안 쓴 토큰을 돌려줄 때의 돈: 산 지 7일 안에는 낸 값 그대로, 그 뒤에는 90%(MANUAL.md "9"). 돈을 내지 않고 받은 토큰은 0원이고,
 * 토큰이 줄 때는 그것부터, 그다음에 먼저 산 것부터 준 것으로 봅니다. 돈을 보내고 토큰을 빼는 것은 관리자가 합니다.
 */
@Component
public class TokenRefunds {

    static final Duration WHOLE = Duration.ofDays(7);
    static final int LATER_PERCENT = 90;

    private final TokenAccountRepository accounts;
    private final TokenOrderRepository orders;

    TokenRefunds(TokenAccountRepository accounts, TokenOrderRepository orders) {
        this.accounts = accounts;
        this.orders = orders;
    }

    /** 남은 토큰과 지금 돌려줄 돈. */
    public record Left(long tokens, long won) {
        public static final Left NONE = new Left(0, 0);
    }

    /** 토큰이 남은 회원만 들어 있습니다. */
    @Transactional(readOnly = true)
    public Map<Long, Left> of(Collection<Long> memberIds) {
        var balances = accounts.findAllById(memberIds).stream().filter(account -> account.getBalance() > 0)
                .collect(Collectors.toMap(TokenAccount::getUserId, TokenAccount::getBalance));
        if (balances.isEmpty()) {
            return Map.of();
        }
        var bought = orders.findByUserIdInAndPaidAtNotNullOrderByPaidAtDescIdDesc(balances.keySet()).stream()
                .collect(Collectors.groupingBy(TokenOrder::getUserId));
        bought.replaceAll((member, paid) -> enough(paid, balances.get(member)));
        var lowest = lowest(bought.values().stream().flatMap(List::stream).map(TokenOrder::getId).toList());
        var now = Instant.now();
        var left = new HashMap<Long, Left>();
        balances.forEach((member, tokens) -> {
            var paid = bought.getOrDefault(member, List.of());
            left.put(member, new Left(tokens, won(unused(paid, lowest), paid, now)));
        });
        return left;
    }

    /** 새로 산 것부터, 남은 토큰만큼만: 그보다 먼저 산 것은 남아 있을 수 없습니다. */
    private static List<TokenOrder> enough(List<TokenOrder> newestFirst, long balance) {
        int count = 0;
        for (long tokens = 0; count < newestFirst.size() && tokens < balance; count++) {
            tokens += newestFirst.get(count).getTokens();
        }
        return newestFirst.subList(0, count);
    }

    /** 산 것마다, 그 뒤로 잔액이 가장 적었을 때의 토큰. */
    private Map<Long, Long> lowest(List<Long> orderIds) {
        return orderIds.isEmpty() ? Map.of() : orders.findLowestBalancesSince(orderIds).stream()
                .collect(Collectors.toMap(TokenOrderRepository.Lowest::orderId, TokenOrderRepository.Lowest::balance));
    }

    /** 돈을 낸 토큰 가운데 남은 것: 어느 것을 산 뒤로든, 그때까지 산 것은 그 뒤의 가장 적은 잔액보다 많이 남을 수 없습니다. */
    private static long unused(List<TokenOrder> newestFirst, Map<Long, Long> lowest) {
        long later = 0;
        long unused = Long.MAX_VALUE;
        for (var order : newestFirst) {
            unused = Math.min(unused, later + lowest.getOrDefault(order.getId(), 0L));
            later += order.getTokens();
        }
        return Math.min(unused, later);
    }

    private static long won(long unusedTokens, List<TokenOrder> newestFirst, Instant now) {
        long won = 0;
        long tokens = unusedTokens;
        for (var order : newestFirst) {
            long unused = Math.min(tokens, order.getTokens());
            if (unused == 0) {
                break;
            }
            int percent = now.isBefore(order.getPaidAt().plus(WHOLE)) ? 100 : LATER_PERCENT;
            won += order.getAmount() * unused * percent / (order.getTokens() * 100L);
            tokens -= unused;
        }
        return won;
    }
}
