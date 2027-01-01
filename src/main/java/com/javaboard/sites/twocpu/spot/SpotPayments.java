package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.sites.twocpu.token.OtherDeposits;
import com.javaboard.sites.twocpu.token.SharedAccount;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** 광고 값이 들어왔을 때: 입금 알림으로 저절로({@link OtherDeposits}), 또는 통장을 본 관리자가 배너를 올립니다({@link SpotPoster}). */
@Service
public class SpotPayments implements OtherDeposits {

    private final SpotOrderRepository orders;
    private final SpotLocks locks;
    private final SpotPoster poster;
    private final SharedAccount account;
    private final AuditRecorder auditRecorder;

    SpotPayments(SpotOrderRepository orders, SpotLocks locks, SpotPoster poster, SharedAccount account, AuditRecorder auditRecorder) {
        this.orders = orders;
        this.locks = locks;
        this.poster = poster;
        this.account = account;
        this.auditRecorder = auditRecorder;
    }

    @Override
    public String name() {
        return "배너 광고";
    }

    @Override
    @Transactional(readOnly = true)
    public List<Waiting> waitingDeposits() {
        return orders.findByStatusAndUserIdNotNullAndExpiresAtAfter(SpotOrder.Status.WAITING, Instant.now()).stream()
                .map(order -> new Waiting(order.getId(), order.getDepositor(), order.getAmount())).toList();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean deposited(Long id) {
        var order = locks.order(id);
        return order.getStatus() == SpotOrder.Status.WAITING && order.open(Instant.now()) && poster.post(order);
    }

    /** 관리자가 통장에서 입금을 보고 확인합니다. 기한이 지난 신청도 됩니다. */
    @Transactional
    public void confirm(Long id) {
        var order = locks.order(id);
        if (order.getStatus() != SpotOrder.Status.WAITING || order.getUserId() == null) {
            throw new BusinessException(HttpStatus.CONFLICT, "입금을 기다리는 신청이 아닙니다.");
        }
        if (!poster.post(order)) {
            throw new BusinessException(HttpStatus.CONFLICT, "배너를 올릴 그룹이나 그림이 없습니다. \"파는 자리\"의 배너 그룹을 확인하세요.");
        }
        account.closeWaiting(order.getDepositor(), order.getAmount());
        auditRecorder.recordAdminAction(SpotAuditAction.TWOCPU_SPOT_CONFIRM, String.valueOf(id), null);
    }
}
