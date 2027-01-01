package com.javaboard.sites.twocpu.token;

import java.util.List;

/**
 * 토큰 말고 같은 계좌로 돈을 받는 것(배너 광고). 입금 알림이 오면 토큰 신청과 함께 견주어, 금액과 이름이 같은 신청이 모두 합쳐 꼭
 * 하나일 때만 저절로 처리합니다({@link TokenDeposits}).
 */
public interface OtherDeposits {

    record Waiting(Long id, String depositor, long amount) {
    }

    /** 관리자 화면에서 부르는 이름(예: 배너 광고). */
    String name();

    /** 기한이 남은, 돈을 기다리는 신청들. */
    List<Waiting> waitingDeposits();

    /** 돈이 들어왔습니다. 입금과 같은 트랜잭션에서 부르고, 그 사이 끝났거나 할 수 없으면 {@code false}(입금은 관리자에게 남음). */
    boolean deposited(Long id);
}
