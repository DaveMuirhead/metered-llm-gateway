package com.davemuirhead.metered_llm_gateway.completion;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

/**
 * Plain JUnit tests for {@link UsageEventQueue#backoff(int)}: no Spring context or database.
 * The jitter is random, so each test checks a range, and {@code @RepeatedTest} samples it many times.
 */
class UsageEventQueueBackoffTests {

    @RepeatedTest(100)
    void firstRetryWaitsBetweenHalfAndAllOfTheBaseDelay() {
        assertThat(UsageEventQueue.backoff(1))
                .isBetween(Duration.ofMillis(2500), Duration.ofSeconds(5));
    }

    @RepeatedTest(100)
    void delayDoublesWithEachAttempt() {
        assertThat(UsageEventQueue.backoff(4)) // 5s × 2^3 = 40s
                .isBetween(Duration.ofSeconds(20), Duration.ofSeconds(40));
    }

    @RepeatedTest(100)
    void delayNeverExceedsTheCap() {
        assertThat(UsageEventQueue.backoff(50))
                .isBetween(Duration.ofMinutes(30), Duration.ofHours(1));
    }

    @Test
    void hugeAttemptCountsDoNotOverflow() {
        assertThat(UsageEventQueue.backoff(Integer.MAX_VALUE))
                .isBetween(Duration.ofMinutes(30), Duration.ofHours(1));
    }
}
