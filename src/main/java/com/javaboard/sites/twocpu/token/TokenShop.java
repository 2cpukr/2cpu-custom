package com.javaboard.sites.twocpu.token;

import com.javaboard.dto.common.PageNavigation;
import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberLookup;
import com.javaboard.service.settings.DisplayTime;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** 판매자가 보는 것: 남은 토큰과 내역, 토큰 사기 신청과 취소. 신청은 회원마다 하나만 기다립니다. */
@Service
public class TokenShop {

    /** 신청 하나의 돈. 값과 개수를 함께 아주 크게 정한 묶음은 팔지 않습니다(계산이 넘치지 않게). */
    private static final long MOST_WON = 1_000_000_000;

    private static final int PAGE_SIZE = 20;

    private final TokenOrderRepository orders;
    private final TokenHistoryRepository histories;
    private final TokenLedger ledger;
    private final TokenSellers sellers;
    private final TokenSettings settings;
    private final MemberLookup members;
    private final DisplayTime displayTime;
    private final EntityManager entityManager;

    TokenShop(TokenOrderRepository orders, TokenHistoryRepository histories, TokenLedger ledger, TokenSellers sellers,
              TokenSettings settings, MemberLookup members, DisplayTime displayTime, EntityManager entityManager) {
        this.orders = orders;
        this.histories = histories;
        this.ledger = ledger;
        this.sellers = sellers;
        this.settings = settings;
        this.members = members;
        this.displayTime = displayTime;
        this.entityManager = entityManager;
    }

    /** 고를 수 있는 묶음 하나. */
    public record Choice(int tokens, long won) {
    }

    /** 기다리는 신청: 보낼 돈과 계좌, 이름, 기한. */
    public record Waiting(int amount, String account, String depositor, String until) {
    }

    public record Row(String time, String description, long delta, long balanceAfter) {
    }

    /** 내 토큰. {@code buying}: 살 수 있거나 기다리는 신청이 있어 "토큰 사기"를 보임. */
    public record Mine(long balance, boolean buying, boolean waiting, Page<Row> rows) {
    }

    /** 판매자가 아니고 토큰 내역도 없는 회원에게는 없는 화면입니다. */
    @Transactional(readOnly = true)
    public Mine mine(Long memberId, int page) {
        boolean seller = sellers.anywhere(memberId);
        if (!seller && !ledger.has(memberId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "페이지를 찾을 수 없습니다.");
        }
        var rows = rows(memberId, PageNavigation.index(page));
        if (rows.getTotalPages() > 0 && rows.getNumber() >= rows.getTotalPages()) {
            rows = rows(memberId, rows.getTotalPages() - 1);
        }
        boolean waiting = waitingOrder(memberId).isPresent();
        return new Mine(ledger.balance(memberId), waiting || seller && settings.selling(), waiting,
                rows.map(row -> new Row(displayTime.format(row.getCreatedAt()), row.getDescription(), row.getDelta(), row.getBalanceAfter())));
    }

    private Page<TokenHistory> rows(Long memberId, int index) {
        return histories.findByUserIdOrderByIdDesc(memberId, PageRequest.of(index, PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public Optional<Waiting> waiting(Long memberId) {
        return waitingOrder(memberId).map(order -> new Waiting(order.getAmount(),
                settings.account(), order.getDepositor(), displayTime.lastDay(order.getExpiresAt())));
    }

    private Optional<TokenOrder> waitingOrder(Long memberId) {
        return orders.findFirstByUserIdAndStatusAndExpiresAtAfterOrderByIdDesc(memberId, TokenOrder.Status.WAITING, Instant.now());
    }

    /** 살 수 있는 묶음들. 판매자가 아니거나 팔지 않는 동안에는 없는 화면입니다. */
    @Transactional(readOnly = true)
    public List<Choice> choices(Long memberId) {
        if (!settings.selling() || !sellers.anywhere(memberId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "페이지를 찾을 수 없습니다.");
        }
        long won = settings.won();
        return settings.packages().stream().map(tokens -> new Choice(tokens, tokens * won))
                .filter(choice -> choice.won() <= MOST_WON).toList();
    }

    @Transactional
    public void order(Long memberId, int tokens, String depositor) {
        var choice = choices(memberId).stream().filter(each -> each.tokens() == tokens).findFirst()
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT, "tokens", "살 토큰을 다시 고르세요."));
        members.hold(memberId); // 두 번 눌러도 신청은 하나
        if (waitingOrder(memberId).isPresent()) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 입금을 기다리는 신청이 있습니다.");
        }
        orders.save(new TokenOrder(memberId, tokens, Math.toIntExact(choice.won()), depositor,
                displayTime.endOf(LocalDate.parse(displayTime.today()).plusDays(settings.waitingDays()))));
    }

    /** 이미 돈이 들어와 끝난 신청은 그대로입니다. */
    @Transactional
    public void cancel(Long memberId) {
        members.hold(memberId);
        waitingOrder(memberId).ifPresent(order -> {
            entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
            if (order.waiting(Instant.now())) {
                order.cancel();
            }
        });
    }
}
