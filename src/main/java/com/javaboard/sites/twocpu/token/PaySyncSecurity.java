package com.javaboard.sites.twocpu.token;

import com.javaboard.security.restriction.OpenWhileReadOnly;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/** 웹훅 주소 하나만의 보안: 로그인도 세션도 CSRF 토큰도 없이 받고, 누가 보냈는지는 서명으로 봅니다({@link PaySync}). */
@Configuration
class PaySyncSecurity {

    @Bean
    @Order(-2)
    SecurityFilterChain paySyncSecurityFilterChain(HttpSecurity http) throws Exception {
        return http.securityMatcher(PaySyncController.PATH)
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }

    /** 사이트를 읽기 전용으로 둔 동안에 들어온 돈도 적습니다. */
    @Bean
    OpenWhileReadOnly paySyncOpenWhileReadOnly() {
        return () -> List.of(PaySyncController.PATH);
    }
}
