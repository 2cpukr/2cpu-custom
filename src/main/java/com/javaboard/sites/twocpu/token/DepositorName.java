package com.javaboard.sites.twocpu.token;

import java.text.Normalizer;

/** 신청에 적은 입금자 이름과 은행이 알려 준 이름이 같은지. */
final class DepositorName {

    /** 은행은 긴 이름을 잘라서 알리므로, 이만큼은 보이는 이름만 앞부분으로 견줍니다. */
    private static final int CUT = 6;

    private DepositorName() {
    }

    /** 띄어쓰기와 글자 모양(㈜와 (주))의 차이는 보지 않습니다. */
    static boolean same(String asked, String seen) {
        var wanted = plain(asked);
        var given = plain(seen);
        return !given.isEmpty() && (wanted.equals(given)
                || given.codePointCount(0, given.length()) >= CUT && wanted.startsWith(given));
    }

    private static String plain(String name) {
        return Normalizer.normalize(name, Normalizer.Form.NFKC).replaceAll("\\s+", "");
    }
}
