package com.javaboard.sites.twocpu.support;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 테스트 DB가 메모리 H2가 아니면 빈을 만들기 전에(Hibernate가 표를 지우고 만들기 전에) 테스트를 멈춥니다. {@code .env}를
 * 불러온 셸의 {@code SPRING_DATASOURCE_URL}이 테스트 설정을 이겨 실제 DB를 지우는 일을 막습니다. 테스트 classpath의
 * {@code META-INF/spring.factories}로 모든 테스트 컨텍스트에 붙고, jar와 bootRun에는 들어가지 않습니다.
 * javaboard {@code support/TestDatabaseGuard}와 같은 일을 합니다(테스트 기반을 함께 쓰게 되면 가장 먼저 옮길 것).
 */
public class TestDatabaseGuard implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        // 모든 설정 원본이 모인 뒤, 빈이 생기기 전에 확인합니다.
        context.addBeanFactoryPostProcessor(beanFactory -> check(context.getEnvironment().getProperty("spring.datasource.url")));
    }

    static void check(String url) {
        if (url == null || url.startsWith("jdbc:h2:mem:")) {
            return;
        }
        throw new IllegalStateException("테스트는 실제 DB를 쓰지 않습니다(표를 지우고 만듦). spring.datasource.url이 실제 DB를 "
                + "가리킵니다. SPRING_DATASOURCE_*(.env를 불러온 셸 등)를 지우고 다시 돌리세요.");
    }
}
