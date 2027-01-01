package com.javaboard.sites.twocpu.token;

import com.javaboard.service.settings.SettingCache;
import com.javaboard.service.settings.SiteSettingDefinition;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_MOCKS;
import static org.mockito.Mockito.mock;

/** 장터 토큰 설정: 처음 값은 토큰 한 개가 1원이고, 개수와 값에 작은 한도를 두지 않음. */
class TokenSettingsTest {

    private final Map<String, SiteSettingDefinition> definitions = new TokenSettings(mock(SettingCache.class, RETURNS_MOCKS)).siteSettings().stream()
            .collect(Collectors.toMap(SiteSettingDefinition::key, Function.identity()));

    @Test
    void aTokenStartsAtOneWon() {
        assertThat(definitions.get(TokenSettings.WON.key()).defaultValue()).isEqualTo("1");
        assertThat(definitions.get(TokenSettings.PER_POST.key()).defaultValue()).isEqualTo("1000");
        assertThat(definitions.get(TokenSettings.TOP_WEEK.key()).defaultValue()).isEqualTo("5000");
        assertThat(TopShare.sharedPrice(5_000, 20)).isEqualTo(4_000);
        assertThat(definitions.get(TokenSettings.PACKAGES_KEY).defaultValue()).isEqualTo("10000,50000");
    }

    @Test
    void onlyWhatIsNoCountIsRefused() {
        for (var key : new String[]{TokenSettings.PER_POST.key(), TokenSettings.WON.key(), TokenSettings.PACKAGES_KEY, TokenSettings.TOP_WEEK.key()}) {
            var definition = definitions.get(key);
            assertThat(definition.normalizer().apply("1000000")).as(key).contains("1000000");
            assertThat(definition.normalizer().apply("0").isPresent()).as(key).isEqualTo(key.equals(TokenSettings.TOP_WEEK.key()));
            assertThat(definition.normalizer().apply("천")).as(key).isEmpty();
            assertThat(definition.description() + definition.invalidMessage()).as(key).doesNotContain("~");
        }
        assertThat(definitions.get(TokenSettings.PACKAGES_KEY).normalizer().apply(" 50000, 10000")).contains("10000,50000");
    }
}
