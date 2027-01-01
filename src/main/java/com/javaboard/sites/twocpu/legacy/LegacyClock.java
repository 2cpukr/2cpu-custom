package com.javaboard.sites.twocpu.legacy;

import com.javaboard.config.StorageTimeZone;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 옛 DB의 시각 글자(한국 시각, {@code 0000-00-00 00:00:00}은 "없음")를 새 DB의 저장 시간대
 * ({@link StorageTimeZone})로 바꿉니다. 서버 시간대는 쓰지 않습니다.
 */
public final class LegacyClock {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter YMD = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final ZoneId source;
    private final ZoneId storage;

    public LegacyClock(ZoneId source, ZoneId storage) {
        this.source = source;
        this.storage = storage;
    }

    /** {@code yyyy-MM-dd HH:mm:ss}(뒤 소수점 무시) 또는 {@code yyyy-MM-dd}. 비었거나 0년이면 null. */
    public LocalDateTime dateTime(String value) {
        if (value == null || value.isBlank() || value.startsWith("0000")) {
            return null;
        }
        var text = value.trim();
        try {
            LocalDateTime local = text.length() >= 19
                    ? LocalDateTime.parse(text.substring(0, 19), DATE_TIME)
                    : LocalDate.parse(text.substring(0, Math.min(10, text.length()))).atStartOfDay();
            return convert(local);
        } catch (DateTimeParseException | IndexOutOfBoundsException wrong) {
            return null;
        }
    }

    /** 그누보드4의 {@code yyyyMMdd} 날짜(탈퇴일·차단일). 비었으면 null. */
    public LocalDateTime ymd(String value) {
        if (value == null || value.isBlank() || value.length() < 8) {
            return null;
        }
        try {
            return convert(LocalDate.parse(value.trim().substring(0, 8), YMD).atStartOfDay());
        } catch (DateTimeParseException wrong) {
            return null;
        }
    }

    /** 지금(저장 시간대). */
    public LocalDateTime now() {
        return LocalDateTime.now(storage);
    }

    private LocalDateTime convert(LocalDateTime local) {
        return local.atZone(source).withZoneSameInstant(storage).toLocalDateTime();
    }
}
