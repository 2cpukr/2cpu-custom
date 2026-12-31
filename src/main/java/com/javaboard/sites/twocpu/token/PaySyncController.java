package com.javaboard.sites.twocpu.token;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

/**
 * 페이싱크의 웹훅 주소: 계좌에 돈이 들어오면({@code transaction.created}) 한 번 알려 옵니다. 서명이 맞지 않으면 401, 비밀값이 없으면
 * 404. 모르는 알림은 받았다고만 답합니다(그러지 않으면 페이싱크가 되풀이해 보냄).
 */
@RestController
class PaySyncController {

    static final String PATH = "/hooks/paysync";

    private static final int MOST_BYTES = 64 * 1024;
    private static final int EXTERNAL_ID = 100;

    private final PaySync paySync;
    private final TokenDeposits deposits;
    private final JsonMapper json;

    PaySyncController(PaySync paySync, TokenDeposits deposits, JsonMapper json) {
        this.paySync = paySync;
        this.deposits = deposits;
        this.json = json;
    }

    @PostMapping(PATH)
    ResponseEntity<Void> receive(@RequestHeader(name = "webhook-id", required = false) String id,
                                 @RequestHeader(name = "webhook-timestamp", required = false) String timestamp,
                                 @RequestHeader(name = "webhook-signature", required = false) String signature,
                                 HttpServletRequest request) throws IOException {
        if (!paySync.on()) {
            return ResponseEntity.notFound().build();
        }
        var body = request.getInputStream().readNBytes(MOST_BYTES + 1);
        if (body.length > MOST_BYTES || !paySync.signed(id, timestamp, signature, body)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        JsonNode event;
        try {
            event = json.readTree(body);
        } catch (JacksonException e) {
            return ResponseEntity.badRequest().build();
        }
        return "transaction.created".equals(event.path("type").asString("")) ? deposit(event.path("data"))
                : ResponseEntity.noContent().build();
    }

    private ResponseEntity<Void> deposit(JsonNode data) {
        var externalId = data.path("id").asString("");
        long amount = data.path("amount").asLong(0);
        if (externalId.isEmpty() || externalId.length() > EXTERNAL_ID || amount <= 0) {
            return ResponseEntity.badRequest().build();
        }
        try {
            deposits.receive(externalId, data.path("depositorName").asString("").strip(), amount, time(data.path("receivedAt").asString("")));
        } catch (DataIntegrityViolationException e) {
            if (!deposits.known(externalId)) { // 같은 알림이 한꺼번에 둘 온 것이 아님
                throw e;
            }
        }
        return ResponseEntity.noContent().build();
    }

    private static Instant time(String text) {
        try {
            return OffsetDateTime.parse(text).toInstant();
        } catch (DateTimeParseException e) {
            return Instant.now();
        }
    }
}
