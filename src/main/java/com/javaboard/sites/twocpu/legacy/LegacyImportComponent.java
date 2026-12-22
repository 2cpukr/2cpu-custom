package com.javaboard.sites.twocpu.legacy;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 변환기 부품: 처음 쓸 때 만들어집니다. {@link LegacyImportRunner}가 변환기를 켰을 때만 쓰므로 평소 사이트에서는 만들어지지
 * 않습니다(옛 주소 넘기기 {@link LegacyUrlController}만 늘 있음). 조건({@code @ConditionalOnProperty})으로 고르지 않는 것은
 * jar를 빌드할 때 빈을 미리 정해 두기 때문입니다(javaboard {@code PreparedStart}).
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Component
@Lazy
public @interface LegacyImportComponent {
}
