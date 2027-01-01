package com.javaboard.sites.twocpu.token;

import com.javaboard.service.member.verification.EmailVerificationSettings;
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
 * 관리자 "사이트 설정"의 "장터 토큰" 그룹: 글 하나에 드는 토큰, 맨 위 광고의 토큰과 수, 토큰 한 개의 값, 살 수 있는 묶음, 받을 계좌, 입금을 기다리는 날.
 * 계좌와 값이 바뀌면 돈이 다른 곳으로 가므로 최고 관리자만 보고 바꿉니다.
 */
@Component
public class TokenSettings implements SiteSettingDefinitions {

    /** 계산이 넘치지 않게만 막는 크기(개수와 값 모두). 이보다 작은 한도는 두지 않습니다(사용자 결정 2027-01-01). */
    static final int MOST_TOKENS = 50_000_000;

    /** 처음에는 토큰 한 개가 1원입니다(사용자 결정 2027-01-01). */
    public static final NumberSetting PER_POST = new NumberSetting("twocpu.token_per_post", 1_000, 1, MOST_TOKENS);
    /** 장터 맨 위 단독 광고 1주. 0이면 새 광고를 받지 않습니다. */
    public static final NumberSetting TOP_WEEK = new NumberSetting("twocpu.token_top_week", 5_000, 0, MOST_TOKENS);
    /** 공유 광고가 단독보다 얼마나 싼지(%). */
    public static final NumberSetting TOP_DISCOUNT = new NumberSetting("twocpu.token_top_discount", 20, 0, 90);
    public static final NumberSetting TOP_SLOTS = new NumberSetting("twocpu.token_top_slots", 3, 1, 10);
    public static final NumberSetting WON = new NumberSetting("twocpu.token_won", 1, 1, MOST_TOKENS);
    public static final String PACKAGES_KEY = "twocpu.token_packages";
    public static final String ACCOUNT_KEY = "twocpu.token_account";
    public static final NumberSetting WAITING_DAYS = new NumberSetting("twocpu.token_waiting_days", 3, 1, 30);

    static final String IDLE_SUBJECT_KEY = "twocpu.token_idle_subject";
    static final String IDLE_BODY_KEY = "twocpu.token_idle_body";
    static final String TOKENS = "{토큰}";
    static final String LOGIN_LINK = "{로그인링크}";
    static final String PURGE_DATE = "{정리날짜}";
    private static final String SITE_NAME = EmailVerificationSettings.SITE_NAME;
    private static final String DEFAULT_IDLE_SUBJECT = "[" + SITE_NAME + "] 남은 장터 토큰 안내 입니다";
    private static final String DEFAULT_IDLE_BODY = "안녕하세요.\n\n" + SITE_NAME + " 입니다.\n\n오랫동안 오지 않으셔서 알려 드립니다. 장터 토큰 "
            + TOKENS + "개가 그대로 남아 있습니다.\n\n아래 링크에서 로그인하면 토큰을 계속 쓸 수 있고, 환불을 신청할 수도 있습니다.\n\n" + LOGIN_LINK
            + "\n\n" + PURGE_DATE + "까지 한 번도 오지 않으시면 개인정보 보호를 위해 탈퇴 처리하고, 남은 토큰도 사라집니다.";

    private static final String DEFAULT_PACKAGES = "10000,50000";
    private static final int MOST_PACKAGES = 6;
    private static final Pattern PACKAGES = Pattern.compile("\\s*\\d{1,8}(\\s*,\\s*\\d{1,8})*\\s*");

    private final CachedSetting<Integer> perPost;
    private final CachedSetting<Integer> topWeek;
    private final CachedSetting<Integer> topDiscount;
    private final CachedSetting<Integer> topSlots;
    private final CachedSetting<Integer> won;
    private final CachedSetting<List<Integer>> packages;
    private final CachedSetting<String> account;
    private final CachedSetting<Integer> waitingDays;
    private final CachedSetting<String> idleSubject;
    private final CachedSetting<String> idleBody;

    public TokenSettings(SettingCache cache) {
        this.perPost = cache.number(PER_POST);
        this.topWeek = cache.number(TOP_WEEK);
        this.topDiscount = cache.number(TOP_DISCOUNT);
        this.topSlots = cache.number(TOP_SLOTS);
        this.won = cache.number(WON);
        this.packages = cache.of(PACKAGES_KEY, TokenSettings::packages, List.of(10_000, 50_000));
        this.account = cache.of(ACCOUNT_KEY, value -> Optional.of(value.strip()), "");
        this.waitingDays = cache.number(WAITING_DAYS);
        this.idleSubject = cache.of(IDLE_SUBJECT_KEY, EmailVerificationSettings::subject, DEFAULT_IDLE_SUBJECT);
        this.idleBody = cache.of(IDLE_BODY_KEY, TokenSettings::idleBody, DEFAULT_IDLE_BODY);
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
                PER_POST.definition("장터에 글을 쓰거나 끌어 올릴 때 드는 토큰. 모자라면 포인트로 냄", "1 이상의 숫자로 적어 주세요."),
                TOP_WEEK.definition("판매자가 자기 글을 장터 맨 위에 1주 단독으로 광고할 때 드는 토큰. 0이면 새 광고를 받지 않음", "0 이상의 숫자로 적어 주세요."),
                TOP_DISCOUNT.definition("공유 광고의 할인(%). 공유는 자리를 나눠 돌아가며 보이는 광고. 끝수는 내리고 한 개는 받음(5,000개에 20%면 4,000개). 지금 몇 개인지는 장터 토큰 화면에 보임", "0~90 사이의 숫자로 적어 주세요."),
                TOP_SLOTS.definition("장터마다 맨 위에 함께 보이는 광고 수. 한 자리는 늘 공유 광고의 것이라 단독은 하나 적게 팔고, 1이면 공유만 팖", "1~10 사이의 숫자로 적어 주세요."),
                WON.definition("토큰 한 개의 값(원). 이미 한 신청은 그때 값 그대로", "1 이상의 숫자로 적어 주세요."),
                new SiteSettingDefinition(PACKAGES_KEY, "STRING", DEFAULT_PACKAGES,
                        "판매자가 고를 수 있는 토큰 개수. 쉼표로 나눠 여섯 가지까지(예: 10000,50000)",
                        value -> packages(value).map(list -> list.stream().map(String::valueOf).collect(Collectors.joining(","))),
                        "1 이상의 숫자를 쉼표로 나눠 여섯 가지까지 적어 주세요."),
                SiteSettingDefinition.text(ACCOUNT_KEY, "", "입금을 받을 계좌(예: 국민은행 000000-00-000000 예금주). 비우면 토큰을 팔지 않음"),
                WAITING_DAYS.definition("신청한 뒤 입금을 기다리는 날(1~30). 지난 신청에는 저절로 넣지 않음", "입금을 기다리는 날은 1~30일이어야 합니다."),
                new SiteSettingDefinition(IDLE_SUBJECT_KEY, "STRING", DEFAULT_IDLE_SUBJECT,
                        "토큰이 남았는데 오래 안 온 회원에게 보내는 메일의 제목(" + SITE_NAME + " 사용 가능)", EmailVerificationSettings::subject,
                        EmailVerificationSettings.INVALID_SUBJECT),
                new SiteSettingDefinition(IDLE_BODY_KEY, "STRING", DEFAULT_IDLE_BODY, "그 메일의 본문(" + TOKENS + " 필수, "
                        + SITE_NAME + "·" + LOGIN_LINK + "·" + PURGE_DATE + " 사용 가능). 보내는 때는 글 쓴 회원 정리 기간과 같고, 그 기간이 0이면 보내지 않음",
                        TokenSettings::idleBody, EmailVerificationSettings.invalidText(TOKENS)));
    }

    private static Optional<String> idleBody(String value) {
        return EmailVerificationSettings.text(value, TOKENS);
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
    public int topWeek() { return topWeek.get(); }
    int topDiscount() { return topDiscount.get(); }
    /** 공유 광고 1주의 토큰. 광고를 받지 않으면 0. */
    public int topShared() { return topWeek() == 0 ? 0 : TopShare.sharedPrice(topWeek(), topDiscount()); }
    /** 자리가 하나뿐이면 단독은 팔지 않습니다. */
    public boolean sellsAlone() { return TopShare.alonePlaces(topSlots()) > 0; }
    int topSlots() { return topSlots.get(); }
    public int won() { return won.get(); }
    List<Integer> packages() { return packages.get(); }
    String account() { return account.get(); }
    String idleSubject() { return idleSubject.get(); }
    String idleBody() { return idleBody.get(); }
    int waitingDays() { return waitingDays.get(); }

    /** 받을 계좌가 있을 때만 팝니다. */
    public boolean selling() {
        return !account().isEmpty();
    }
}
