package com.javaboard.sites.twocpu.spot;

import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.admin.dashboard.AdminTodo;
import com.javaboard.service.admin.dashboard.AdminTodoSource;
import com.javaboard.sites.twocpu.token.BankAlerts;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 대시보드의 할 일: 배너 광고에서 관리자를 기다리는 것. */
@Component
@Order(65)
class SpotTodos implements AdminTodoSource {

    private final SpotOrderRepository orders;
    private final SpotItemRepository items;
    private final SpotHidden hidden;
    private final BankAlerts alerts;
    private final AdminMenuAccess menuAccess;

    SpotTodos(SpotOrderRepository orders, SpotItemRepository items, SpotHidden hidden, BankAlerts alerts, AdminMenuAccess menuAccess) {
        this.orders = orders;
        this.items = items;
        this.hidden = hidden;
        this.alerts = alerts;
        this.menuAccess = menuAccess;
    }

    /** 입금은 알림으로 저절로 확인하지 않을 때만 관리자가 통장을 봅니다. */
    @Override
    @Transactional(readOnly = true)
    public List<AdminTodo> waiting() {
        if (!menuAccess.canRead(SpotAdminView.MENU)) {
            return List.of();
        }
        var todos = new ArrayList<AdminTodo>();
        todos.add(todo("배너 광고 확인", items.countToReview()));
        if (!alerts.automatic()) {
            todos.add(todo("배너 광고 입금 확인", orders.countByStatusAndUserIdNotNullAndExpiresAtAfter(SpotOrder.Status.WAITING, Instant.now())));
        }
        todos.add(todo("안 나오는 배너 광고", hidden.count()));
        todos.add(todo("배너 광고 환불", items.countRefundsDue()));
        return todos;
    }

    private static AdminTodo todo(String name, long count) {
        return new AdminTodo(name, count, SpotAdminView.PATH);
    }
}
