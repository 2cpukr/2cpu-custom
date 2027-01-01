package com.javaboard.sites.twocpu.token;

import com.javaboard.config.StorageTimeZone;
import com.javaboard.domain.maillog.MailRequestKind;
import com.javaboard.service.common.Placeholders;
import com.javaboard.service.mail.MailService;
import com.javaboard.service.member.MailRequestLog;
import com.javaboard.service.member.idle.IdleMemberCleanup;
import com.javaboard.service.member.verification.EmailVerificationSettings;
import com.javaboard.service.settings.CachedSetting;
import com.javaboard.service.settings.DisplayTime;
import com.javaboard.service.settings.NumberSetting;
import com.javaboard.service.settings.SettingCache;
import com.javaboard.service.system.JobLabel;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

/**
 * 토큰이 남은 회원에게는 다른 글 쓴 회원이 정리될 때(사이트 설정 {@code member.idle_months_writer}, 기본 5년) 알리기만 하고
 * 정리하지 않습니다(사용자 결정 2027-01-01). 정리는 {@link TokenHolders#YEARS}년이 지난 뒤입니다. 안 오는 동안 한 번만
 * 알리고, 왔다가 다시 오래 안 오면 또 알립니다. 메일을 보낼 수 없으면 적지 않고 다음에 다시 봅니다.
 */
@Component
class TokenIdleNotices {

    /** 하루에 보낼 메일. */
    private static final int DAILY = 50;

    private final TokenAccountRepository accounts;
    private final TokenSettings settings;
    private final EmailVerificationSettings siteName;
    private final MailService mails;
    private final MailRequestLog requests;
    private final DisplayTime displayTime;
    private final CachedSetting<Integer> months;

    TokenIdleNotices(TokenAccountRepository accounts, TokenSettings settings, EmailVerificationSettings siteName, MailService mails,
                     MailRequestLog requests, DisplayTime displayTime, SettingCache cache) {
        this.accounts = accounts;
        this.settings = settings;
        this.siteName = siteName;
        this.mails = mails;
        this.requests = requests;
        this.displayTime = displayTime;
        this.months = cache.number(new NumberSetting(IdleMemberCleanup.WRITER_KEY, 60, 0, 120));
    }

    @JobLabel("토큰이 남은 오래 안 온 회원에게 알림")
    @Scheduled(cron = "0 35 4 * * *", zone = "${" + StorageTimeZone.PROPERTY + ":Asia/Seoul}")
    @Transactional
    public int run() {
        if (months.get() <= 0 || !mails.available()) {
            return 0;
        }
        var now = Instant.now();
        var before = now.atOffset(ZoneOffset.UTC).minusMonths(months.get()).toInstant();
        int told = 0;
        for (var holder : accounts.findUntold(before, TokenHolders.keptSince(now), Limit.of(DAILY))) {
            if (accounts.markTold(holder.userId(), now, before) == 0) {
                continue; // 다른 서버가 먼저 알림
            }
            var ends = holder.lastVisit().atOffset(ZoneOffset.UTC).plusYears(TokenHolders.YEARS).toInstant();
            var values = Map.of(TokenSettings.TOKENS, String.format("%,d", holder.balance()),
                    TokenSettings.LOGIN_LINK, mails.link("/login"), TokenSettings.PURGE_DATE, displayTime.formatDate(ends));
            mails.send(holder.email(), siteName.withSiteName(settings.idleSubject()),
                    Placeholders.fill(siteName.withSiteName(settings.idleBody()), values), null,
                    requests.sending(MailRequestKind.IDLE_NOTICE, holder.userId(), holder.email()));
            told++;
        }
        return told;
    }
}
