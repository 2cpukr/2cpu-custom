package com.javaboard.sites.twocpu.token;

import com.javaboard.service.settings.CachedSetting;
import com.javaboard.service.settings.NumberSetting;
import com.javaboard.service.settings.SettingCache;
import com.javaboard.service.settings.SiteSettingDefinition;
import com.javaboard.service.settings.SiteSettingDefinitions;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 관리자 "사이트 설정"의 "장터 토큰" 그룹: 글 하나에 드는 토큰, 토큰 한 개의 값, 살 수 있는 묶음, 받을 계좌, 입금을 기다리는 날.
 * 계좌와 값이 바뀌면 돈이 다른 곳으로 가므로 최고 관리자만 보고 바꿉니다.
 */
@Component
public class TokenSettings implements SiteSettingDefinitions {

    public static final NumberSetting PER_POST = new NumberSetting("twocpu.token_per_post", 1, 1, 100);
    public static final NumberSetting WON = new NumberSetting("twocpu.token_won", 1_000, 1, 100_000);
    public static final String PACKAGES_KEY = "twocpu.token_packages";
    public static final String ACCOUNT_KEY = "twocpu.token_account";
    public static final NumberSetting WAITING_DAYS = new NumberSetting("twocpu.token_waiting_days", 3, 1, 30);

    private static final String DEFAULT_PACKAGES = "50,100,200";
    private static final int MOST_PACKAGES = 6;
    /** 한 번에 사거나 넣을 수 있는 토큰. */
    static final int MOST_TOKENS = 10_000;
    private static final Pattern PACKAGES = Pattern.compile("\\s*\\d{1,5}(\\s*,\\s*\\d{1,5})*\\s*");

    private final CachedSetting<Integer> perPost;
    private final CachedSetting<Integer> won;
    private final CachedSetting<List<Integer>> packages;
    private final CachedSetting<String> account;
    private final CachedSetting<Integer> waitingDays;

    public TokenSettings(SettingCache cache) {
        this.perPost = cache.number(PER_POST);
        this.won = cache.number(WON);
        this.packages = cache.of(PACKAGES_KEY, TokenSettings::packages, List.of(50, 100, 200));
        this.account = cache.of(ACCOUNT_KEY, value -> Optional.of(value.strip()), "");
        this.waitingDays = cache.number(WAITING_DAYS);
    }

    @Override
    public String settingGroup() {
        return "장터 토큰";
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
                PER_POST.definition("장터에 글을 쓰거나 끌어 올릴 때 드는 토큰(1~100). 모자라면 포인트로 냄", "글 하나에 드는 토큰은 1~100개여야 합니다."),
                WON.definition("토큰 한 개의 값(원, 1~100000). 이미 한 신청은 그때 값 그대로", "토큰 한 개의 값은 1~100000원이어야 합니다."),
                new SiteSettingDefinition(PACKAGES_KEY, "STRING", DEFAULT_PACKAGES,
                        "판매자가 고를 수 있는 토큰 개수. 쉼표로 나눠 여섯 가지까지(예: 50,100,200)",
                        value -> packages(value).map(list -> list.stream().map(String::valueOf).collect(Collectors.joining(","))),
                        "토큰 개수는 1~10000을 쉼표로 나눠 여섯 가지까지 적어 주세요."),
                SiteSettingDefinition.text(ACCOUNT_KEY, "", "입금을 받을 계좌(예: 국민은행 000000-00-000000 예금주). 비우면 토큰을 팔지 않음"),
                WAITING_DAYS.definition("신청한 뒤 입금을 기다리는 날(1~30). 지난 신청에는 저절로 넣지 않음", "입금을 기다리는 날은 1~30일이어야 합니다."));
    }

    private static Optional<List<Integer>> packages(String value) {
        if (value == null || !PACKAGES.matcher(value).matches()) {
            return Optional.empty();
        }
        var sizes = new TreeSet<Integer>();
        for (var size : value.split(",")) {
            sizes.add(Integer.parseInt(size.strip()));
        }
        return sizes.size() <= MOST_PACKAGES && sizes.first() >= 1 && sizes.last() <= MOST_TOKENS
                ? Optional.of(List.copyOf(sizes)) : Optional.empty();
    }

    public int perPost() { return perPost.get(); }
    public int won() { return won.get(); }
    List<Integer> packages() { return packages.get(); }
    String account() { return account.get(); }
    int waitingDays() { return waitingDays.get(); }

    /** 받을 계좌가 있을 때만 팝니다. */
    public boolean selling() {
        return !account().isEmpty();
    }
}
