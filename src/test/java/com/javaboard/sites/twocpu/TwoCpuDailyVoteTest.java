package com.javaboard.sites.twocpu;

import com.javaboard.service.minigame.vote.DailyVoteStock;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.assertj.core.api.Assertions.assertThat;

/** A vs B: 관리자 "미니 게임"에 처음 들어 있는 질문은 2cpu의 것(custom/application.yml의 javaboard.daily-vote.questions). */
class TwoCpuDailyVoteTest extends WebIntegrationTest {

    @Autowired
    private DailyVoteStock stock;

    @Test
    void theQuestionsAreTheSitesOwnAndAllDifferent() {
        assertThat(stock.questions()).hasSize(100).doesNotHaveDuplicates()
                .contains(new DailyVoteStock.Question("타워 서버", "랙 서버"));
    }
}
