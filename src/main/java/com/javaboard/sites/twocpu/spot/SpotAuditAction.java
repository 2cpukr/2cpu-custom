package com.javaboard.sites.twocpu.spot;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;
import com.javaboard.service.audit.AuditActionSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** 관리자가 "배너 판매"에서 한 일. 대상은 번호만 적습니다. */
public enum SpotAuditAction implements AuditActionType {
    TWOCPU_SPOT_APPROVE("/items/{id}/approve", "TWOCPU_SPOT_ITEM"),
    TWOCPU_SPOT_REFUSE("/items/{id}/refuse", "TWOCPU_SPOT_ITEM"),
    TWOCPU_SPOT_PICTURE_APPROVE("/items/{id}/picture/approve", "TWOCPU_SPOT_ITEM"),
    TWOCPU_SPOT_PICTURE_REFUSE("/items/{id}/picture/refuse", "TWOCPU_SPOT_ITEM"),
    TWOCPU_SPOT_STOP("/items/{id}/stop", "TWOCPU_SPOT_ITEM"),
    TWOCPU_SPOT_REFUND("/items/{id}/refund", "TWOCPU_SPOT_ITEM"),
    TWOCPU_SPOT_CONFIRM("/orders/{id}/confirm", "TWOCPU_SPOT_ORDER"),
    TWOCPU_SPOT_TAX("/orders/{id}/tax", "TWOCPU_SPOT_ORDER"),
    TWOCPU_SPOT_PLACE_ADD("/places", "TWOCPU_SPOT"),
    TWOCPU_SPOT_PLACE_CHANGE("/places/{id}", "TWOCPU_SPOT");

    private final String path;
    private final String targetType;

    SpotAuditAction(String path, String targetType) {
        this.path = SpotAdminApiController.PATH + path;
        this.targetType = targetType;
    }

    @Override public AuditLogKind kind() { return AuditLogKind.ADMIN; }
    @Override public String httpMethod() { return "POST"; }
    @Override public String path() { return path; }
    @Override public String targetType() { return targetType; }

    @Configuration
    static class Source {
        @Bean
        AuditActionSource twoCpuSpotAuditActions() {
            return () -> List.of(SpotAuditAction.values());
        }
    }
}
