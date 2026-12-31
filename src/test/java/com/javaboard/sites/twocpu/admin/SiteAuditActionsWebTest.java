package com.javaboard.sites.twocpu.admin;

import com.javaboard.domain.audit.AuditActionType;
import com.javaboard.domain.audit.AuditLogKind;
import com.javaboard.service.audit.AuditActionSource;
import com.javaboard.service.audit.AuditActions;
import com.javaboard.service.audit.AuditNames;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The combined build takes a site's audit actions (javaboard AuditActionSource): a TWOCPU_ action declared here is
 * known to the core's recorder and listed on the admin audit log screen's choice, after the core's.
 */
class SiteAuditActionsWebTest extends WebIntegrationTest {

    enum SampleAction implements AuditActionType {
        TWOCPU_SAMPLE_UPDATE;

        @Override public AuditLogKind kind() { return AuditLogKind.ADMIN; }
        @Override public String httpMethod() { return "PUT"; }
        @Override public String path() { return "/api/admin/twocpu/sample"; }
        @Override public String targetType() { return "TWOCPU_SAMPLE"; }
    }

    @TestConfiguration
    static class SampleActions {
        @Bean
        AuditActionSource twoCpuSampleAuditActions() {
            return () -> List.of(SampleAction.values());
        }
    }

    @Autowired
    private AuditActions actions;
    @Autowired
    private AuditNames names;
    @Autowired
    private List<AuditActionSource> sources;

    @Test
    void aSiteActionIsKnownAndListedWithTheAdminActions() {
        assertThat(actions.known(SampleAction.TWOCPU_SAMPLE_UPDATE)).isTrue();
        assertThat(actions.names(AuditLogKind.ADMIN)).contains("SITE_SETTING_UPDATE").endsWith("TWOCPU_SAMPLE_UPDATE");
    }

    /** A new one needs a line in audit-names/twocpu.txt: without it the log and the dashboard show the code. */
    @Test
    void everyActionOfTheSiteAndWhatItChangesHasAName() {
        var ours = sources.stream().flatMap(source -> source.auditActions().stream())
                .filter(action -> action.name().startsWith("TWOCPU_") && !(action instanceof SampleAction)).toList();
        assertThat(ours).isNotEmpty().allSatisfy(action -> {
            assertThat(names.action(action.name())).as(action.name()).isNotEqualTo(action.name());
            assertThat(names.target(action.targetType(), null)).as(action.targetType()).isNotEqualTo(action.targetType());
        });
    }
}
