package com.javaboard.sites.twocpu.seller;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;
import com.javaboard.service.audit.AuditActionSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** 관리자가 "장터 판매자"에서 한 일. 대상은 회원이고, 상세에는 아무것도 적지 않습니다. */
public enum SellerAuditAction implements AuditActionType {
    TWOCPU_SELLER_APPROVE("/api/admin/twocpu/sellers/{id}/approve"),
    TWOCPU_SELLER_REFUSE("/api/admin/twocpu/sellers/{id}/refuse"),
    TWOCPU_SELLER_ADD("/api/admin/twocpu/sellers"),
    TWOCPU_SELLER_REMOVE("/api/admin/twocpu/sellers/{id}/remove");

    private final String path;

    SellerAuditAction(String path) {
        this.path = path;
    }

    @Override public AuditLogKind kind() { return AuditLogKind.ADMIN; }
    @Override public String httpMethod() { return "POST"; }
    @Override public String path() { return path; }
    @Override public String targetType() { return "MEMBER"; }

    @Configuration
    static class Source {
        @Bean
        AuditActionSource twoCpuSellerAuditActions() {
            return () -> List.of(SellerAuditAction.values());
        }
    }
}
