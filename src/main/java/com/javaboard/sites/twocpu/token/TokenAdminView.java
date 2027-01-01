package com.javaboard.sites.twocpu.token;

import com.javaboard.dto.member.LogPersonal;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.admin.dashboard.AdminTodo;
import com.javaboard.service.admin.dashboard.AdminTodoSource;
import com.javaboard.service.member.MemberDisplayNames;
import com.javaboard.service.member.MemberMask;
import com.javaboard.service.settings.DisplayTime;
import org.springframework.core.annotation.Order;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 관리자 "장터 토큰" 화면에 보이는 것과 대시보드의 할 일. 회원의 닉네임은 가리고("개인정보 보기"로 엶), 입금자 이름은 통장과 견줘야 하는
 * 동안(기다리는 신청과 입금)만 그대로 보입니다.
 */
@Component
@Order(30)
class TokenAdminView implements AdminTodoSource {

    static final String MENU = "twocpu-tokens";
    static final String PATH = "/admin/" + MENU;

    private static final int PAGE_SIZE = 20;
    private static final int MOST = 100;

    private final TokenOrderRepository orders;
    private final TokenDepositRepository deposits;
    private final MemberDisplayNames names;
    private final DisplayTime displayTime;
    private final PaySync paySync;
    private final AdminMenuAccess menuAccess;
    private final List<OtherDeposits> others;

    TokenAdminView(TokenOrderRepository orders, TokenDepositRepository deposits, MemberDisplayNames names, DisplayTime displayTime,
                   PaySync paySync, AdminMenuAccess menuAccess, List<OtherDeposits> others) {
        this.orders = orders;
        this.deposits = deposits;
        this.names = names;
        this.displayTime = displayTime;
        this.paySync = paySync;
        this.menuAccess = menuAccess;
        this.others = others;
    }

    /**
     * @param open "입금 확인"을 누를 수 있음(기한이 지났어도 한동안)
     * @param late 기한이 지나 "빼기"도 누를 수 있음
     */
    record OrderRow(Long id, String time, String member, boolean named, String depositor, int amount, int tokens, String status, boolean open, boolean late) {
    }

    record DepositRow(Long id, String time, String depositor, long amount, String reason) {
    }

    record Choice(Long id, String label, int tokens, int amount) {
    }

    /** 맞는 신청이 없어 남은 입금과, 이을 수 있는 신청들. */
    record Unmatched(long total, List<DepositRow> rows, List<Choice> orders) {
    }

    @Transactional(readOnly = true)
    public Page<OrderRow> orders(int page) {
        var found = orders.findAllByOrderByIdDesc(PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
        var members = names(found.getContent());
        var now = Instant.now();
        return found.map(order -> row(order, members, now));
    }

    private OrderRow row(TokenOrder order, Map<Long, String> members, Instant now) {
        boolean waiting = order.waiting(now);
        boolean open = order.payable(now);
        return new OrderRow(order.getId(), displayTime.formatMinutes(order.getCreatedAt()),
                MemberDisplayNames.maskedNameOf(members, order.getUserId()),
                MemberDisplayNames.knownNameOf(members, order.getUserId()) != null,
                open ? order.getDepositor() : MemberMask.nickname(order.getDepositor()), order.getAmount(), order.getTokens(),
                switch (order.getStatus()) {
                    case WAITING -> waiting ? "입금 기다림" : "기한 지남";
                    case AUTO -> "자동 처리";
                    case MANUAL -> "관리자가 처리";
                    case CANCELED -> "취소";
                }, open, open && !waiting);
    }

    private Map<Long, String> names(List<TokenOrder> rows) {
        return names.of(rows.stream().map(TokenOrder::getUserId).filter(Objects::nonNull).collect(Collectors.toSet()));
    }

    @Transactional(readOnly = true)
    public Unmatched unmatched() {
        var waiting = deposits.findByStatusOrderByReceivedAtDescIdDesc(TokenDeposit.Status.WAITING, Limit.of(MOST));
        if (waiting.isEmpty()) {
            return new Unmatched(0, List.of(), List.of());
        }
        var now = Instant.now();
        var open = orders.findByStatusAndUserIdNotNullAndExpiresAtAfterOrderByIdDesc(TokenOrder.Status.WAITING, now.minus(TokenOrder.LATE), Limit.of(MOST));
        var members = names(open);
        return new Unmatched(waiting.size() < MOST ? waiting.size() : deposits.countByStatus(TokenDeposit.Status.WAITING),
                waiting.stream().map(deposit -> new DepositRow(deposit.getId(), displayTime.formatMinutes(deposit.getReceivedAt()),
                        deposit.getDepositor(), deposit.getAmount(), elsewhere(deposit).orElseGet(() -> reason(deposit, open, now)))).toList(),
                open.stream().map(order -> new Choice(order.getId(), "%s %,d원 (입금자 %s%s)".formatted(
                        MemberDisplayNames.maskedNameOf(members, order.getUserId()), order.getAmount(), order.getDepositor(),
                        order.waiting(now) ? "" : ", 기한 지남"), order.getTokens(), order.getAmount())).toList());
    }

    /** 같은 이름으로 돈을 기다리는 다른 신청(배너 광고)이 있으면 그 화면에서 볼 수 있게. */
    private Optional<String> elsewhere(TokenDeposit deposit) {
        return others.stream().filter(other -> other.waitingDeposits().stream()
                        .anyMatch(order -> DepositorName.same(order.depositor(), deposit.getDepositor())))
                .map(other -> "같은 이름의 %s 신청이 있음".formatted(other.name())).findFirst();
    }

    private static String reason(TokenDeposit deposit, List<TokenOrder> open, Instant now) {
        var named = open.stream().filter(order -> DepositorName.same(order.getDepositor(), deposit.getDepositor())).toList();
        if (named.isEmpty()) {
            return "같은 이름의 신청이 없음";
        }
        var same = named.stream().filter(order -> order.getAmount() == deposit.getAmount()).toList();
        if (same.isEmpty()) {
            return "신청은 %,d원".formatted(named.getFirst().getAmount());
        }
        return same.stream().noneMatch(order -> order.waiting(now)) ? "기한이 지난 신청" : same.size() > 1 ? "맞는 신청이 둘 이상" : "입금 뒤에 신청함";
    }

    @Transactional(readOnly = true)
    public Optional<LogPersonal> personal(long orderId) {
        return orders.findById(orderId).filter(order -> order.getUserId() != null)
                .map(order -> LogPersonal.named(order.getUserId(), names.known(order.getUserId()), null));
    }

    /** 확인할 입금. 페이싱크를 쓰지 않으면 통장을 봐야 하는 신청도, 기한이 지난 것까지 셉니다. */
    @Override
    @Transactional(readOnly = true)
    public List<AdminTodo> waiting() {
        if (!menuAccess.canRead(MENU)) {
            return List.of();
        }
        long count = deposits.countByStatus(TokenDeposit.Status.WAITING)
                + (paySync.on() ? 0 : orders.countByStatusAndUserIdNotNullAndExpiresAtAfter(
                        TokenOrder.Status.WAITING, Instant.now().minus(TokenOrder.LATE)));
        return List.of(new AdminTodo("장터 토큰 입금", count, PATH));
    }
}
