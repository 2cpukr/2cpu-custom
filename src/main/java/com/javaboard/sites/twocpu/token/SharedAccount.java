package com.javaboard.sites.twocpu.token;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 토큰과 다른 것({@link OtherDeposits})이 함께 쓰는 입금 계좌. 설정은 "장터 토큰"의 계좌와 입금을 기다리는 날입니다. */
@Component
public class SharedAccount {

    private static final int MOST = 100;

    private final TokenSettings settings;
    private final TokenDepositRepository deposits;
    private final PaySync paySync;

    SharedAccount(TokenSettings settings, TokenDepositRepository deposits, PaySync paySync) {
        this.settings = settings;
        this.deposits = deposits;
        this.paySync = paySync;
    }

    /** 계좌를 적어 두어 팔 수 있는지. */
    public boolean open() {
        return settings.selling();
    }

    public String account() {
        return settings.account();
    }

    public int waitingDays() {
        return settings.waitingDays();
    }

    /** 입금 알림을 받아 저절로 처리하는지. */
    public boolean automatic() {
        return paySync.on();
    }

    /** 관리자가 통장을 보고 확인한 돈의 알림이 "확인할 입금"에 하나 남아 있으면 함께 닫습니다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void closeWaiting(String depositor, long amount) {
        var same = deposits.findByStatusOrderByReceivedAtDescIdDesc(TokenDeposit.Status.WAITING, Limit.of(MOST)).stream()
                .filter(deposit -> deposit.getAmount() == amount && DepositorName.same(depositor, deposit.getDepositor())).toList();
        if (same.size() == 1) {
            same.getFirst().close(TokenDeposit.Status.USED);
        }
    }
}
