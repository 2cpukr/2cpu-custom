package com.javaboard.sites.twocpu.legacy;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;
import com.javaboard.service.audit.AuditActionSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 변환기 감사 작업: 옮기기를 한 번 끝낼 때마다 관리자 감사 로그에 시스템 작업으로 한 줄(옮긴 수만, 개인정보 없음).
 * 감사 로그 화면의 "작업 구분"에 늘 보이도록 변환기를 켜지 않아도 등록합니다.
 */
public enum LegacyAuditAction implements AuditActionType {
    TWOCPU_LEGACY_IMPORT;

    @Override public AuditLogKind kind() { return AuditLogKind.ADMIN; }
    /** 주소로 하는 작업이 아니라 변환기 실행(사이트 대신 기동)이라 그 표시. */
    @Override public String httpMethod() { return "RUN"; }
    @Override public String path() { return "/twocpu/legacy-import"; }
    @Override public String targetType() { return "TWOCPU_LEGACY"; }

    @Configuration
    static class Source {
        @Bean
        AuditActionSource twoCpuLegacyAuditActions() {
            return () -> List.of(LegacyAuditAction.values());
        }
    }
}
