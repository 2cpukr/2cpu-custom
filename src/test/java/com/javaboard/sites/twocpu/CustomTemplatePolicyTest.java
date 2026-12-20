package com.javaboard.sites.twocpu;

import com.javaboard.config.TemplatePolicy;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * custom/ templates and scripts follow javaboard's Content-Security-Policy rules (no inline scripts or styles, no
 * on* handlers, assets through th:src/th:href, no outside scripts), checked with javaboard's own rules so a screen the
 * browser would silently break fails the build instead.
 */
class CustomTemplatePolicyTest {

    @Test
    void customTemplatesFollowTheContentSecurityPolicy() {
        assertThat(Path.of("custom/templates")).isDirectory();
        assertThat(TemplatePolicy.templateViolations(Path.of("custom/templates"))).isEmpty();
    }

    @Test
    void customScriptsDoNotBuildInlineStylesOrHandlers() {
        assertThat(TemplatePolicy.scriptViolations(Path.of("custom/static/site-ui"))).isEmpty();
    }
}
