package com.javaboard.sites.twocpu.token;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 페이싱크 알림의 서명: 우리 비밀값으로 방금 만든 것만 받고, 비밀값이 없으면 주소가 없는 것처럼 답합니다. */
class PaySyncTest {

    private static final String SECRET = "whsec_" + Base64.getEncoder().encodeToString("paysync-test-only".getBytes(StandardCharsets.UTF_8));
    private static final byte[] BODY = "{}".getBytes(StandardCharsets.UTF_8);

    static String signature(String secret, String id, String time, String body) throws Exception {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(Base64.getDecoder().decode(secret.substring("whsec_".length())), "HmacSHA256"));
        return "v1," + Base64.getEncoder().encodeToString(mac.doFinal((id + "." + time + "." + body).getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void onlyWhatIsSignedNowWithTheSecretIsTaken() throws Exception {
        var paySync = new PaySync(SECRET);
        var now = String.valueOf(Instant.now().getEpochSecond());
        var good = signature(SECRET, "msg", now, "{}");
        assertThat(paySync.signed("msg", now, good, BODY)).isTrue();
        assertThat(paySync.signed("msg", now, "v1,AAAA " + good, BODY)).as("one of two signatures").isTrue();
        assertThat(paySync.signed("msg", now, good, "{ }".getBytes(StandardCharsets.UTF_8))).as("another body").isFalse();
        assertThat(paySync.signed("other", now, good, BODY)).isFalse();
        assertThat(paySync.signed("msg", now, null, BODY)).isFalse();
        assertThat(paySync.signed("msg", "soon", good, BODY)).isFalse();
        var old = String.valueOf(Instant.now().minusSeconds(301).getEpochSecond());
        assertThat(paySync.signed("msg", old, signature(SECRET, "msg", old, "{}"), BODY)).as("sent again later").isFalse();
    }

    @Test
    void withoutASecretThereIsNoSuchAddressAndNothingIsSigned() throws Exception {
        var off = new PaySync("");
        assertThat(off.on()).isFalse();
        assertThat(off.signed("msg", String.valueOf(Instant.now().getEpochSecond()), "v1,", BODY)).isFalse();
        assertThat(new PaySyncController(off, null, new JsonMapper()).receive("msg", "1", "v1,", new MockHttpServletRequest())
                .getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void aSecretThatIsNotOneStopsTheStartWithoutShowingIt() {
        assertThatThrownBy(() -> new PaySync("whsec_*한글*")).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("TWOCPU_PAYSYNC_WEBHOOK_SECRET").hasMessageNotContaining("한글");
    }

    @Test
    void namesAreTheSameWhateverTheSpacesAndCutLongOnesMatch() {
        assertThat(DepositorName.same("서버 나라", "서버나라")).isTrue();
        assertThat(DepositorName.same("㈜램수집", "(주)램수집")).isTrue();
        assertThat(DepositorName.same("(주)서버나라컴퓨터", "(주)서버나라")).as("cut by the bank").isTrue();
        assertThat(DepositorName.same("김서버", "김")).as("too short to be a cut name").isFalse();
        assertThat(DepositorName.same("김서버", "김서버나라")).isFalse();
        assertThat(DepositorName.same("김서버", "")).isFalse();
    }
}
