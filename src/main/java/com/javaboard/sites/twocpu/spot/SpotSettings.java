package com.javaboard.sites.twocpu.spot;

import com.javaboard.service.settings.CachedSetting;
import com.javaboard.service.settings.NumberSetting;
import com.javaboard.service.settings.SettingCache;
import com.javaboard.service.settings.SiteSettingDefinition;
import com.javaboard.service.settings.SiteSettingDefinitions;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * 관리자 "사이트 설정"의 "배너 판매" 그룹: 받을 계좌와 입금을 기다리는 날. 장터 토큰의 설정과 따로입니다(사용자 결정 2027-01-01).
 * 계좌가 바뀌면 돈이 다른 곳으로 가므로 최고 관리자만 보고 바꿉니다.
 */
@Component
public class SpotSettings implements SiteSettingDefinitions {

    static final String ACCOUNT_KEY = "twocpu.spot_account";
    static final NumberSetting WAITING_DAYS = new NumberSetting("twocpu.spot_waiting_days", 3, 1, 30);

    private final CachedSetting<String> account;
    private final CachedSetting<Integer> waitingDays;

    public SpotSettings(SettingCache cache) {
        this.account = cache.of(ACCOUNT_KEY, value -> Optional.of(value.strip()), "");
        this.waitingDays = cache.number(WAITING_DAYS);
    }

    @Override
    public String settingGroup() {
        return "배너 판매";
    }

    @Override
    public boolean superAdminOnly(String key) {
        return true;
    }

    @Override
    public List<String> startingOrder() {
        return siteSettings().stream().map(SiteSettingDefinition::key).toList();
    }

    @Override
    public List<SiteSettingDefinition> siteSettings() {
        return List.of(
                SiteSettingDefinition.text(ACCOUNT_KEY, "", "배너 광고 값을 받을 계좌(예: 국민은행 000000-00-000000 예금주). 비우면 광고를 팔지 않음"),
                WAITING_DAYS.definition("광고를 승인한 뒤 입금을 기다리는 날(1~30). 첫 광고가 시작하는 날은 넘기지 않음", "입금을 기다리는 날은 1~30일이어야 합니다."));
    }

    String account() { return account.get(); }
    int waitingDays() { return waitingDays.get(); }

    /** 받을 계좌가 있을 때만 팝니다. */
    boolean selling() {
        return !account().isEmpty();
    }
}
