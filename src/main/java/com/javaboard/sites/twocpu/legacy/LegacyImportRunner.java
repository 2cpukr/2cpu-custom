package com.javaboard.sites.twocpu.legacy;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

/**
 * 변환기를 켜고 기동하면({@code TWOCPU_LEGACY_IMPORT_ENABLED=true}) 사이트 대신 변환만 하고 끝납니다:
 * {@code TWOCPU_LEGACY_IMPORT_MODE=report}(기본)는 옮길 게시판과 수만 보이고, {@code import}는 옮깁니다.
 * 사용법은 MANUAL.md "옛 2cpu.co.kr 데이터 옮기기".
 */
@Component
@EnableConfigurationProperties(LegacyImportProperties.class)
public class LegacyImportRunner implements ApplicationRunner {

    private final ObjectProvider<LegacyImporter> importer;
    private final LegacyImportProperties properties;
    private final ConfigurableApplicationContext application;

    public LegacyImportRunner(ObjectProvider<LegacyImporter> importer, LegacyImportProperties properties,
                              ConfigurableApplicationContext application) {
        this.importer = importer;
        this.properties = properties;
        this.application = application;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.enabled()) {
            return;
        }
        if (properties.importing()) {
            importer.getObject().importAll();
        } else {
            importer.getObject().report();
        }
        if (properties.exitWhenDone()) {
            System.exit(SpringApplication.exit(application, () -> 0));
        }
    }
}
