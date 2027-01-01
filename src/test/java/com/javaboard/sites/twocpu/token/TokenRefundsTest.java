package com.javaboard.sites.twocpu.token;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 돌려줄 돈은 돈을 내고 산 것 가운데 남은 만큼만. 아이디는 "rfd-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TokenRefundsTest extends TokenTestBase {

    @Autowired
    private TokenRefunds refunds;

    @BeforeAll
    void seed() {
        market("rfd");
    }

    /** 100개를 100,000원에. */
    private void pay(long member) {
        var order = transaction.execute(status -> orders.save(
                new TokenOrder(member, 100, 100_000, "환불시험", Instant.now().plus(Duration.ofDays(1)))));
        arriving.confirm(order.getId());
    }

    /** 지금까지의 모든 일을 며칠 전으로. */
    private void daysPass(long member, int days) {
        for (var column : List.of("twocpu_token_orders SET paid_at", "twocpu_token_histories SET created_at")) {
            var table = column.substring(0, column.indexOf(' '));
            var name = column.substring(column.lastIndexOf(' ') + 1);
            jdbcTemplate.query("SELECT id, " + name + " FROM " + table + " WHERE user_id = ?", row -> {
                jdbcTemplate.update("UPDATE " + column + " = ? WHERE id = ?",
                        Timestamp.from(row.getTimestamp(2).toInstant().minus(Duration.ofDays(days))), row.getLong(1));
            }, member);
        }
    }

    private void assertLeft(long member, long tokens, long won) {
        assertThat(refunds.of(List.of(member))).containsEntry(member, new TokenRefunds.Left(tokens, won));
    }

    @Test
    void tokensGivenAfterTheBoughtOnesWereUsedAreWorthNothing() {
        long member = seller("rfd-used", "환불다쓴이");
        pay(member);
        give(member, -100);
        give(member, 20);
        assertLeft(member, 20, 0);
        pay(member);
        assertLeft(member, 120, 100_000);
    }

    @Test
    void tokensOfOneWonEachAreWorthWhatWasPaid() {
        long member = seller("rfd-won", "환불일원이");
        var order = transaction.execute(status -> orders.save(
                new TokenOrder(member, 50_000, 50_000, "환불일원", Instant.now().plus(Duration.ofDays(1)))));
        arriving.confirm(order.getId());
        give(member, -1_000);
        assertLeft(member, 49_000, 49_000);
        daysPass(member, 8);
        assertLeft(member, 49_000, 44_100);
    }

    @Test
    void givenTokensGoFirstThenTheOldestBought() {
        long member = seller("rfd-mixed", "환불섞인이");
        give(member, 20);
        pay(member);
        give(member, -20);
        assertLeft(member, 100, 100_000);
        give(member, -40);
        assertLeft(member, 60, 60_000);
        give(member, 30);
        assertLeft(member, 90, 60_000);
    }

    @Test
    void afterSevenDaysNinetyPercent() {
        long member = seller("rfd-late", "환불오랜이");
        pay(member);
        give(member, -50);
        daysPass(member, 8);
        assertLeft(member, 50, 45_000);
        pay(member);
        assertLeft(member, 150, 145_000);
        give(member, -70);
        assertLeft(member, 80, 80_000);
    }

    @Test
    void onlyGivenTokensAndNoneAtAll() {
        long given = seller("rfd-given", "환불받은이");
        give(given, 10);
        assertLeft(given, 10, 0);
        long none = seller("rfd-none", "환불없는이");
        assertThat(refunds.of(List.of(none))).isEmpty();
    }
}
