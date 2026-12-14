package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class TokenBucketLimiterTest {

  static class MutableClock extends Clock {
    private Instant now = Instant.parse("2026-12-12T10:00:00Z");

    void advance(Duration d) {
      now = now.plus(d);
    }

    @Override
    public java.time.ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(java.time.ZoneId zone) {
      return this;
    }

    @Override
    public Instant instant() {
      return now;
    }
  }

  @Test
  void blocksAfterTheLimitAndTellsHowLongToWait() {
    var clock = new MutableClock();
    var limiter = new TokenBucketLimiter(2, 60, clock);

    assertThat(limiter.tryAcquire("a").allowed()).isTrue();
    assertThat(limiter.tryAcquire("a").allowed()).isTrue();
    var blocked = limiter.tryAcquire("a");

    assertThat(blocked.allowed()).isFalse();
    assertThat(blocked.retryAfterSeconds()).isEqualTo(60);
    assertThat(blocked.remaining()).isZero();
  }

  @Test
  void allowsAgainInANewWindowAndKeysAreIndependent() {
    var clock = new MutableClock();
    var limiter = new TokenBucketLimiter(1, 60, clock);
    limiter.tryAcquire("a");

    assertThat(limiter.tryAcquire("b").allowed()).isTrue();
    clock.advance(Duration.ofSeconds(61));
    assertThat(limiter.tryAcquire("a").allowed()).isTrue();
  }
}
