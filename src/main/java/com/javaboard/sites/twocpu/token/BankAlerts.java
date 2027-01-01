package com.javaboard.sites.twocpu.token;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 은행의 입금 알림(페이싱크). 토큰이 아닌 것({@link OtherDeposits})도 이 알림으로 입금을 확인합니다. */
@Component
public class BankAlerts {

    private static final int MOST = 100;

    private final TokenDepositRepository deposits;
    private final PaySync paySync;

    BankAlerts(TokenDepositRepository deposits, PaySync paySync) {
        this.deposits = deposits;
        this.paySync = paySync;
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
