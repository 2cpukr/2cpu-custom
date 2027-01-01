package com.javaboard.sites.twocpu.token;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;
import com.javaboard.service.audit.AuditActionSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/** 관리자가 "장터 토큰"에서 한 일. 상세에는 개수와 번호만 적고 이름은 적지 않습니다. */
public enum TokenAuditAction implements AuditActionType {
    /** 토큰을 주거나 뺌(환불할 때도). 대상은 회원. */
    TWOCPU_TOKEN_GRANT("/api/admin/twocpu/tokens/grants", "MEMBER"),
    /** 통장에서 본 입금으로 신청에 토큰을 넣음. */
    TWOCPU_TOKEN_CONFIRM("/api/admin/twocpu/tokens/orders/{id}/confirm", "TWOCPU_TOKEN_ORDER"),
    /** 기한이 지난 신청을 뺌. */
    TWOCPU_TOKEN_DROP("/api/admin/twocpu/tokens/orders/{id}/drop", "TWOCPU_TOKEN_ORDER"),
    /** 안 맞은 입금을 신청에 이음. */
    TWOCPU_TOKEN_ASSIGN("/api/admin/twocpu/tokens/deposits/{id}/assign", "TWOCPU_TOKEN_DEPOSIT"),
    /** 토큰과 상관없는 입금을 목록에서 뺌. */
    TWOCPU_TOKEN_DISMISS("/api/admin/twocpu/tokens/deposits/{id}/dismiss", "TWOCPU_TOKEN_DEPOSIT"),
    /** 장터 맨 위 광고를 내리고 남은 토큰을 돌려줌. */
    TWOCPU_TOKEN_TOP_END("/api/admin/twocpu/tokens/tops/{id}/end", "TWOCPU_TOKEN_TOP");

    private final String path;
    private final String targetType;

    TokenAuditAction(String path, String targetType) {
        this.path = path;
        this.targetType = targetType;
    }

    @Override public AuditLogKind kind() { return AuditLogKind.ADMIN; }
    @Override public String httpMethod() { return "POST"; }
    @Override public String path() { return path; }
    @Override public String targetType() { return targetType; }

    @Configuration
    static class Source {
        @Bean
        AuditActionSource twoCpuTokenAuditActions() {
            return () -> List.of(TokenAuditAction.values());
        }
    }
}
