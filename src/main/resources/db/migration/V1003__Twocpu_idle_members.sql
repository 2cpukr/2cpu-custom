-- 옛 2cpu.co.kr에서 옮긴 회원과 옮긴 때. 오래 안 온 회원 정리(javaboard IdleMemberCleanup)가 옮긴 날부터 세게 합니다.
CREATE TABLE twocpu_moved_members (
    user_id BIGINT NOT NULL,
    moved_at TIMESTAMP NOT NULL,
    PRIMARY KEY (user_id)
);

-- 오래 오지 않은 회원에게 토큰이 남아 있다고 알린 때(com.javaboard.sites.twocpu.token.TokenIdleNotices).
ALTER TABLE twocpu_token_accounts ADD COLUMN idle_told_at TIMESTAMP;
