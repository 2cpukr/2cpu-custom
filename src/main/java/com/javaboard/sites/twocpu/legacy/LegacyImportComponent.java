package com.javaboard.sites.twocpu.legacy;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 변환기 부품: {@code twocpu.legacy-import.enabled=true}(환경변수 {@code TWOCPU_LEGACY_IMPORT_ENABLED})일 때만 빈이
 * 됩니다. 평소 사이트에는 변환기가 없습니다(옛 주소 넘기기 {@link LegacyUrlController}만 늘 있음).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
@ConditionalOnProperty(prefix = "twocpu.legacy-import", name = "enabled", havingValue = "true")
public @interface LegacyImportComponent {
}
