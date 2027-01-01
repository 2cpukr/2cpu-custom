package com.javaboard.sites.twocpu.spot;

import com.javaboard.exception.BusinessException;
import com.javaboard.service.member.MemberLookup;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 신청을 바꾸기 전에 잡는 것: 회원 행, 그다음 신청 행. 회원의 취소와 입금, 관리자의 승인이 차례로 됩니다. */
@Component
class SpotLocks {

    /** 신청을 잡은 뒤의 광고 하나. */
    record Held(SpotOrder order, SpotItem item) {
    }

    private final SpotOrderRepository orders;
    private final SpotItemRepository items;
    private final MemberLookup members;
    private final EntityManager entityManager;

    SpotLocks(SpotOrderRepository orders, SpotItemRepository items, MemberLookup members, EntityManager entityManager) {
        this.orders = orders;
        this.items = items;
        this.members = members;
        this.entityManager = entityManager;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void member(Long memberId) {
        members.hold(memberId);
    }

    /** 잡은 뒤 다시 읽은 신청. */
    @Transactional(propagation = Propagation.MANDATORY)
    public SpotOrder order(Long orderId) {
        var order = orders.findById(orderId).orElseThrow(SpotLocks::gone);
        if (order.getUserId() != null) {
            members.hold(order.getUserId());
        }
        entityManager.refresh(order, LockModeType.PESSIMISTIC_WRITE);
        return order;
    }

    /** 그 신청을 잡은 뒤 다시 읽은 광고. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Held item(Long itemId) {
        var item = items.findById(itemId).orElseThrow(SpotLocks::gone);
        var order = order(item.getOrderId());
        entityManager.refresh(item);
        return new Held(order, item);
    }

    private static BusinessException gone() {
        return new BusinessException(HttpStatus.NOT_FOUND, "신청을 찾을 수 없습니다.");
    }
}
