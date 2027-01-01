package com.javaboard.sites.twocpu.token;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.message.MessageService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * 들어온 돈을 신청에 잇고 토큰을 넣습니다. 금액과 이름이 같은 신청이 꼭 하나일 때만 저절로 넣고, 없거나 둘 이상이면 관리자가 고를
 * 때까지 남깁니다. 계좌로 돈을 받는 다른 신청({@link OtherDeposits}, 배너 광고)도 함께 견줍니다. 신청 하나에는 한 번만
 * 들어갑니다(회원 행, 신청 행 순서로 잡음). 토큰이 들어가면 산 회원에게 쪽지로 알립니다.
 */
@Service
class TokenDeposits {

    private final TokenDepositRepository deposits;
    private final TokenOrderRepository orders;
    private final TokenLedger ledger;
    private final MemberLookup members;
    private final MessageService messages;
    private final EntityManager entityManager;
    private final List<OtherDeposits> others;

    TokenDeposits(TokenDepositRepository deposits, TokenOrderRepository orders, TokenLedger ledger, MemberLookup members,
                  MessageService messages, EntityManager entityManager, List<OtherDeposits> others) {
        this.deposits = deposits;
        this.orders = orders;
        this.ledger = ledger;
        this.members = members;
        this.messages = messages;
        this.entityManager = entityManager;
        this.others = others;
    }

    @Transactional(readOnly = true)
    public boolean known(String externalId) {
        return deposits.existsByExternalId(externalId);
    }

    /** 새 입금. 같은 입금을 다시 알리면 아무 일도 하지 않습니다. */
    @Transactional
    public void receive(String externalId, String depositor, long amount, Instant receivedAt) {
        if (deposits.existsByExternalId(externalId)) {
            return;
        }
        var name = depositor.length() > TokenDeposit.DEPOSITOR ? depositor.substring(0, TokenDeposit.DEPOSITOR) : depositor;
        var deposit = deposits.saveAndFlush(new TokenDeposit(externalId, name, amount, receivedAt));
        var same = matches(name, amount);
        if (same.size() == 1 && same.getFirst().getAsBoolean()) {
            deposit.close(TokenDeposit.Status.USED);
        }
    }

    /** 이름과 금액이 같은, 기한이 남은 신청마다 그것을 처리하는 일. */
    private List<BooleanSupplier> matches(String depositor, long amount) {
        if (amount < 1 || amount > Integer.MAX_VALUE) {
            return List.of();
        }
        var found = new ArrayList<BooleanSupplier>();
        orders.findByStatusAndAmountAndExpiresAtAfter(TokenOrder.Status.WAITING, (int) amount, Instant.now()).stream()
                .filter(order -> order.getUserId() != null && DepositorName.same(order.getDepositor(), depositor))
                .forEach(order -> found.add(() -> pay(order, TokenOrder.Status.AUTO, order.getTokens(), order.getAmount(), false)));
        for (var other : others) {
            other.waitingDeposits().stream().filter(order -> order.amount() == amount && DepositorName.same(order.depositor(), depositor))
                    .forEach(order -> found.add(() -> other.deposited(order.id())));
        }
        return found;
    }

    /** 관리자가 고른 신청에 입금을 잇습니다. 이름과 금액이 달라도 되고, 기한이 지난 신청도 됩니다. */
    @Transactional
    public TokenOrder assign(Long depositId, Long orderId, int tokens) {
        var order = order(orderId);
        members.hold(order.getUserId());
        var deposit = open(depositId);
        if (!pay(order, TokenOrder.Status.MANUAL, tokens, Math.toIntExact(Math.min(deposit.getAmount(), Integer.MAX_VALUE)), true)) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 끝난 신청입니다. 화면을 새로 고쳐 주세요.");
        }
        deposit.close(TokenDeposit.Status.USED);
        return order;
    }

    /** 관리자가 통장에서 직접 본 입금: 신청한 그대로 토큰을 넣습니다. */
    @Transactional
    public TokenOrder confirm(Long orderId) {
        var order = order(orderId);
        if (!pay(order, TokenOrder.Status.MANUAL, order.getTokens(), order.getAmount(), true)) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 끝난 신청입니다. 화면을 새로 고쳐 주세요.");
        }
        return order;
    }

    /** 기한이 지나도록 돈이 오지 않은 신청을 확인할 것에서 뺍니다. 기한이 남은 신청은 회원만 취소합니다. */
    @Transactional
    public void drop(Long orderId) {
        var order = order(orderId);
        members.hold(order.getUserId());
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        if (order.getStatus() != TokenOrder.Status.WAITING || order.waiting(Instant.now())) {
            throw new BusinessException(HttpStatus.CONFLICT, "기한이 지난 신청만 뺄 수 있습니다. 화면을 새로 고쳐 주세요.");
        }
        order.cancel();
    }

    /** 토큰과 상관없는 입금을 목록에서 뺍니다. */
    @Transactional
    public void dismiss(Long depositId) {
        open(depositId).close(TokenDeposit.Status.DISMISSED);
    }

    private TokenOrder order(Long id) {
        return orders.findById(id).filter(order -> order.getUserId() != null)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "신청을 찾을 수 없습니다."));
    }

    private TokenDeposit open(Long id) {
        var deposit = deposits.findById(id).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "입금을 찾을 수 없습니다."));
        entityManager.refresh(deposit, LockModeType.PESSIMISTIC_WRITE);
        if (deposit.getStatus() != TokenDeposit.Status.WAITING) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 처리한 입금입니다. 화면을 새로 고쳐 주세요.");
        }
        return deposit;
    }

    /** @param late 기한이 지난 신청에도 넣을지 */
    private boolean pay(TokenOrder order, TokenOrder.Status how, int tokens, int amount, boolean late) {
        members.hold(order.getUserId());
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        if (order.getStatus() != TokenOrder.Status.WAITING || !late && !order.waiting(Instant.now())
                || !members.lockMember(order.getUserId())) {
            return false;
        }
        order.pay(how, tokens, amount);
        if (!ledger.change(order.getUserId(), tokens, "토큰 구매 %,d원".formatted(amount))) {
            return false;
        }
        messages.sendFromSite(order.getUserId(), "토큰이 들어왔습니다", """
                입금 %,d원을 확인해 토큰 %,d개를 넣었습니다. 이제 남은 토큰은 %,d개입니다.

                장터에 글을 쓰거나 끌어 올리면 저절로 씁니다. 내역은 마이페이지의 "토큰"에서 볼 수 있습니다."""
                .formatted(amount, tokens, ledger.balance(order.getUserId())), null);
        return true;
    }
}
