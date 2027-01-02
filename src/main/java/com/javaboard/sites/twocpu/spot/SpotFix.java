package com.javaboard.sites.twocpu.spot;

import com.javaboard.controller.admin.banner.BannerSlotPageController;
import com.javaboard.security.menu.AdminMenuAccess;
import com.javaboard.service.banner.BannerGroupAdminService;
import com.javaboard.service.banner.BannerSales;
import org.springframework.stereotype.Component;

/** 광고가 안 나오거나 못 파는 까닭을 고치는 관리자 화면. */
@Component
class SpotFix {

    static final String NO_ACCOUNT = "입금 계좌 없음";

    private final AdminMenuAccess access;

    SpotFix(AdminMenuAccess access) {
        this.access = access;
    }

    /** @return 고칠 화면이 없거나 이 관리자가 열 수 없으면 {@code null} */
    String href(String why, Long groupId) {
        return switch (why) {
            case NO_ACCOUNT -> on("settings", "#setting-" + SpotSettings.ACCOUNT_KEY);
            case "위치 꺼짐", "앞 배너에 가려짐", SpotPlaces.ONE_ONLY -> on(BannerSlotPageController.MENU, "");
            case "그룹 꺼짐", "그룹 시작 전", "그룹 기간 끝남", SpotPlaces.ENDING, "나올 곳 없음" -> on(BannerGroupAdminService.MENU, "#group-" + groupId);
            default -> null;
        };
    }

    /** 배너 그룹 목록에서 읽을 까닭 한 문장. */
    static String sentence(String why) {
        return switch (why) {
            case NO_ACCOUNT -> "입금 받을 계좌가 없습니다.";
            case "위치 꺼짐" -> "배너 위치가 꺼져 있습니다.";
            case "앞 배너에 가려짐" -> "앞 배너에 가려 안 나옵니다.";
            case SpotPlaces.ONE_ONLY -> "1개만 팔 수 있는 위치입니다.";
            case "그룹 꺼짐" -> "그룹을 켜면 다시 팝니다.";
            case "그룹 시작 전" -> "그룹이 나오기 시작하면 팝니다.";
            case "그룹 기간 끝남" -> "그룹의 기간이 끝났습니다.";
            case SpotPlaces.ENDING -> "1주 광고를 다 내기 전에 그룹이 끝납니다.";
            case "나올 곳 없음" -> "나올 곳이 없습니다.";
            default -> why;
        };
    }

    /** 배너 그룹 목록에서 갈 곳과 할 일. 스위치가 바로 위에 있거나 기다리면 되는 까닭에는 {@code null} */
    BannerSales.Fix of(String why, Long groupId) {
        var words = switch (why) {
            case NO_ACCOUNT -> "계좌 적으러 가기";
            case "위치 꺼짐" -> "위치 켜러 가기";
            case "앞 배너에 가려짐" -> "번갈아 나오게 바꾸러 가기";
            case SpotPlaces.ONE_ONLY -> "팔 개수 바꾸러 가기";
            case "그룹 기간 끝남", SpotPlaces.ENDING -> "기간 바꾸러 가기";
            case "나올 곳 없음" -> "자리 고르러 가기";
            default -> null;
        };
        var href = words == null ? null : SpotPlaces.ONE_ONLY.equals(why) ? on(SpotAdminView.MENU, "") : href(why, groupId);
        return href == null ? null : new BannerSales.Fix(words, href);
    }

    private String on(String menu, String at) {
        return access.canRead(menu) ? "/admin/" + menu + at : null;
    }
}
