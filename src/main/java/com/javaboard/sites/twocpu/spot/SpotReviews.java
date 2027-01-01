package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.audit.AuditRecorder;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.sites.twocpu.token.SharedAccount;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 관리자가 신청한 광고를 승인하고 거절하는 일. 신청에 든 것을 모두 확인하면 승인된 것만 합쳐 입금을 기다립니다. */
@Service
public class SpotReviews {

    private final SpotItemRepository items;
    private final SpotLocks locks;
    private final SpotDeadline deadline;
    private final SpotNotices notices;
    private final SharedAccount account;
    private final DisplayTime displayTime;
    private final AuditRecorder auditRecorder;

    SpotReviews(SpotItemRepository items, SpotLocks locks, SpotDeadline deadline, SpotNotices notices, SharedAccount account,
                DisplayTime displayTime, AuditRecorder auditRecorder) {
        this.items = items;
        this.locks = locks;
        this.deadline = deadline;
        this.notices = notices;
        this.account = account;
        this.displayTime = displayTime;
        this.auditRecorder = auditRecorder;
    }

    @Transactional
    public void approve(Long itemId) {
        var held = toReview(itemId);
        held.item().approve();
        finish(held.order());
        auditRecorder.recordAdminAction(SpotAuditAction.TWOCPU_SPOT_APPROVE, String.valueOf(itemId), null);
    }

    @Transactional
    public void refuse(Long itemId, String reason) {
        var held = toReview(itemId);
        held.item().refuse(reason);
        finish(held.order());
        auditRecorder.recordAdminAction(SpotAuditAction.TWOCPU_SPOT_REFUSE, String.valueOf(itemId), null);
    }

    private SpotLocks.Held toReview(Long itemId) {
        var held = locks.item(itemId);
        if (held.order().getStatus() != SpotOrder.Status.REVIEW || held.item().getStatus() != SpotItem.Status.REVIEW) {
            throw new BusinessException(HttpStatus.CONFLICT, "이미 처리했거나 취소한 신청입니다.");
        }
        return held;
    }

    private void finish(SpotOrder order) {
        var all = items.findByOrderIdInOrderByIdAsc(List.of(order.getId()));
        if (all.stream().anyMatch(item -> item.getStatus() == SpotItem.Status.REVIEW)) {
            return;
        }
        var approved = all.stream().filter(item -> item.getStatus() == SpotItem.Status.APPROVED).toList();
        if (approved.isEmpty()) {
            order.refuse();
        } else {
            deadline.wait(order, approved);
        }
        notices.reviewed(order, all, account.account(), displayTime.lastDay(order.getExpiresAt()));
    }
}
