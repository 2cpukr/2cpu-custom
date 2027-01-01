package com.javaboard.sites.twocpu.spot;

import com.javaboard.support.InParallel;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;

import java.net.http.HttpClient;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;

/** 동시에 신청해도 정한 광고 수를 넘지 않고, 신청은 정한 기간만 남습니다. 아이디는 "spk-"로 시작합니다. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SpotKeepingTest extends SpotTestBase {

    @Autowired
    private SpotRetention retention;
    @Autowired
    private SpotMemberCleaner cleaner;
    @Autowired
    private SpotBanners banners;

    private long spot;

    @Override
    String admin() {
        return "spk-admin";
    }

    @BeforeAll
    void seed() throws Exception {
        siteSettings().put(SpotSettings.ACCOUNT_KEY, "국민은행 000000-00-000000 배너");
        menuAdmin(admin(), PASSWORD);
        spot = spot(group("spk_rail", "COMMENTS_BOTTOM"), "보관 시험 자리", 10000, 2);
    }

    @Test
    void theLastSeatIsSoldOnce() throws Exception {
        var clients = new ArrayList<HttpClient>();
        for (int i = 0; i < 4; i++) {
            member("spk-race" + i, "동시신청" + i);
            clients.add(signedIn("spk-race" + i));
        }
        var answers = new ConcurrentLinkedQueue<Integer>();
        InParallel.run(4, n -> answers.add(apply(clients.get(n), "이름", 10000, Map.of(),
                Ad.of(spot, seats.today().plusDays(10), 1, "동시에")).statusCode()));
        assertThat(answers).containsExactlyInAnyOrder(204, 204, 409, 409);
    }

    @Test
    void unpaidOnesGoAfterNinetyDaysAndPaidOnesAfterFiveYears() {
        long member = member("spk-old", "오래된신청");
        long unpaid = order(member, 91, false);
        long recent = order(member, 89, false);
        long paid = order(member, 400, true);
        long ancient = order(member, 365 * 5 + 3, true);
        assertThat(banners.namesInUse()).contains(file(recent)).doesNotContain(file(paid));
        retention.run();
        assertThat(existing(List.of(unpaid, recent, paid, ancient))).containsExactly(recent, paid);

        transaction.executeWithoutResult(status -> cleaner.clean(member));
        assertThat(existing(List.of(recent, paid))).containsExactly(paid);
        assertThat(jdbcTemplate.queryForObject("SELECT user_id FROM twocpu_spot_orders WHERE id = ?", Long.class, paid)).isNull();
    }

    private static String file(long order) {
        return "spk" + order + ".png";
    }

    private List<Long> existing(List<Long> ids) {
        return ids.stream().filter(id -> jdbcTemplate.queryForObject("SELECT count(*) FROM twocpu_spot_orders WHERE id = ?", Integer.class, id) > 0).toList();
    }

    private long order(long member, int daysAgo, boolean paid) {
        var then = Timestamp.from(Instant.now().minus(Duration.ofDays(daysAgo)));
        jdbcTemplate.update("INSERT INTO twocpu_spot_orders (user_id, depositor, status, amount, expires_at, paid_at, created_at) VALUES (?, '이름', ?, 10000, ?, ?, ?)",
                member, paid ? "PAID" : "WAITING", then, paid ? then : null, then);
        long id = order(member);
        jdbcTemplate.update("INSERT INTO twocpu_spot_items (order_id, spot_id, starts_on, ends_on, weeks, won, image_file, image_alt, link_url, status)"
                + " VALUES (?, ?, ?, ?, 1, 10000, ?, '그림', 'https://x.example', 'APPROVED')", id, spot, seats.today().minusDays(daysAgo),
                seats.today().minusDays(daysAgo - 6), file(id));
        return id;
    }
}
