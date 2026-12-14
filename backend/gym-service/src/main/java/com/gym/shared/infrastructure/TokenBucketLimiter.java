package com.gym.shared.infrastructure;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Fixed-window request limiter per key. */
public class TokenBucketLimiter {

  /** Outcome of one attempt. */
  public record Decision(boolean allowed, int limit, int remaining, long retryAfterSeconds) {}

  private record Window(long startSecond, int used) {}

  private final int limit;
  private final long windowSeconds;
  private final Clock clock;
  private final Map<String, Window> windows = new ConcurrentHashMap<>();

  public TokenBucketLimiter(int limit, long windowSeconds, Clock clock) {
    this.limit = limit;
    this.windowSeconds = windowSeconds;
    this.clock = clock;
  }

  public Decision tryAcquire(String key) {
    long now = clock.instant().getEpochSecond();
    Window next =
        windows.compute(
            key,
            (k, current) -> {
              if (current == null || now - current.startSecond() >= windowSeconds) {
                return new Window(now, 1);
              }
              return new Window(current.startSecond(), current.used() + 1);
            });
    boolean allowed = next.used() <= limit;
    long retryAfter = Math.max(1, windowSeconds - (now - next.startSecond()));
    return new Decision(allowed, limit, Math.max(0, limit - next.used()), allowed ? 0 : retryAfter);
  }
}
