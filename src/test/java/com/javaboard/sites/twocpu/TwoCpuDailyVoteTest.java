package com.javaboard.sites.twocpu;

import com.javaboard.service.minigame.vote.DailyVoteStock;
import com.javaboard.support.WebIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.HashSet;

import static org.assertj.core.api.Assertions.assertThat;

/** 오늘의 한 표: 후보가 없는 날의 질문은 2cpu의 것(custom/application.yml의 javaboard.daily-vote.questions). */
class TwoCpuDailyVoteTest extends WebIntegrationTest {

    @Autowired
    private DailyVoteStock stock;

    @Test
    void theQuestionsAreTheSitesOwnAndAllDifferent() {
        assertThat(stock.size()).isEqualTo(100);
        var seen = new HashSet<DailyVoteStock.Question>();
        for (int number = 1; number <= stock.size(); number++) {
            seen.add(stock.at(number));
        }
        assertThat(seen).hasSize(100).contains(new DailyVoteStock.Question("타워 서버", "랙 서버"));
    }
}
