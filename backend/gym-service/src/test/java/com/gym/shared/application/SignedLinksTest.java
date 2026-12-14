package com.gym.shared.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class SignedLinksTest {

  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

  @Test
  void aLinkExpiresAfterItsLifetime() {
    var link = SignedLink.valid("https://storage.example/x", Duration.ofMinutes(5), CLOCK);

    assertThat(link.expiresAt()).isEqualTo(Instant.parse("2026-12-13T10:05:00Z"));
  }

  @Test
  void photoLinksLiveFiveMinutesAndExportLinksFifteen() {
    assertThat(SignedLink.PHOTO_TTL).isEqualTo(Duration.ofMinutes(5));
    assertThat(SignedLink.EXPORT_TTL).isEqualTo(Duration.ofMinutes(15));
  }

  @Test
  void aLinkMustLiveForAPositiveTime() {
    assertThatThrownBy(() -> SignedLink.valid("https://x", Duration.ZERO, CLOCK))
        .isInstanceOf(DomainException.class);
  }
}
