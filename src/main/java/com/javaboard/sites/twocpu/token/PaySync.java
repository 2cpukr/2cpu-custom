package com.javaboard.sites.twocpu.token;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * 페이싱크(paysync.kr)가 보낸 알림인지: 비밀값({@code TWOCPU_PAYSYNC_WEBHOOK_SECRET}, 페이싱크 화면의 {@code whsec_...})으로 만든
 * 서명과 보낸 때를 봅니다. 비밀값이 없으면 알림을 받지 않고, 입금은 관리자가 눌러 넣습니다.
 */
@Component
class PaySync {

    /** 오래된 알림을 다시 보내는 것을 막습니다. */
    private static final Duration FRESH = Duration.ofMinutes(5);
    private static final String PREFIX = "whsec_";
    private static final String VERSION = "v1,";

    private final byte[] key;

    PaySync(@Value("${twocpu.paysync.webhook-secret:}") String secret) {
        this.key = key(secret.strip());
    }

    /** 잘못 적은 비밀값은 기동할 때 알립니다(값은 적지 않음). */
    private static byte[] key(String secret) {
        try {
            return Base64.getDecoder().decode(secret.startsWith(PREFIX) ? secret.substring(PREFIX.length()) : secret);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("TWOCPU_PAYSYNC_WEBHOOK_SECRET이 페이싱크의 웹훅 비밀값(whsec_...)이 아닙니다.");
        }
    }

    boolean on() {
        return key.length > 0;
    }

    /** @param signatures 빈칸으로 나눈 {@code v1,<Base64>}들(비밀값을 바꾸는 동안에는 둘) */
    boolean signed(String id, String timestamp, String signatures, byte[] body) {
        if (!on() || id == null || timestamp == null || signatures == null || !fresh(timestamp)) {
            return false;
        }
        var expected = (VERSION + Base64.getEncoder().encodeToString(hmac(id + "." + timestamp + ".", body)))
                .getBytes(StandardCharsets.UTF_8);
        for (var signature : signatures.split(" ")) {
            if (MessageDigest.isEqual(expected, signature.getBytes(StandardCharsets.UTF_8))) {
                return true;
            }
        }
        return false;
    }

    private static boolean fresh(String timestamp) {
        try {
            return Math.abs(Instant.now().getEpochSecond() - Long.parseLong(timestamp)) <= FRESH.toSeconds();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private byte[] hmac(String head, byte[] body) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            mac.update(head.getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(body);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
