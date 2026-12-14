package com.gym.shared.application;

import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/** A short-lived link to upload or view a stored file. */
public record SignedLink(String url, Instant expiresAt) {

  /** Progress photos: viewing or uploading is allowed for 5 minutes. */
  public static final Duration PHOTO_TTL = Duration.ofMinutes(5);

  /** Personal data exports: the download link works for 15 minutes. */
  public static final Duration EXPORT_TTL = Duration.ofMinutes(15);

  public static SignedLink valid(String url, Duration lifetime, Clock clock) {
    if (lifetime.isZero() || lifetime.isNegative()) {
      throw DomainException.unprocessable("A signed link must live for a positive time.");
    }
    return new SignedLink(url, clock.instant().plus(lifetime));
  }
}
