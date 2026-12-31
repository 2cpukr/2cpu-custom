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
 * 안 쓴 토큰을 돌려줄 때의 돈: 산 지 7일 안에는 낸 값 그대로, 그 뒤에는 90%(MANUAL.md "9"). 남은 토큰은 가장 나중에 산 것부터로 보고,
 * 돈을 내지 않고 받은 토큰은 0원입니다. 돈을 보내고 토큰을 빼는 것은 관리자가 합니다.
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
        var now = Instant.now();
        var left = new HashMap<Long, Left>();
        balances.forEach((member, tokens) -> left.put(member, new Left(tokens, won(tokens, bought.getOrDefault(member, List.of()), now))));
        return left;
    }

    private static long won(long tokens, List<TokenOrder> newestFirst, Instant now) {
        long won = 0;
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
