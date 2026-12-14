package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.gym.shared.application.SignedLink;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class S3ObjectStorageTest {

  private final S3ObjectStorage storage =
      new S3ObjectStorage(
          "http://localhost:9000",
          "gym-private",
          "us-east-1",
          "dev-access",
          "dev-secret",
          Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC));

  @Test
  void uploadLinkUsesTheBucketKeyAndFiveMinuteLifetime() {
    SignedLink link = storage.uploadLink("photos/c1/front.jpg", SignedLink.PHOTO_TTL);

    assertThat(link.url())
        .startsWith("http://localhost:9000/gym-private/photos/c1/front.jpg?")
        .contains("X-Amz-Expires=300")
        .contains("X-Amz-Signature=");
    assertThat(link.expiresAt()).isEqualTo(Instant.parse("2026-12-13T10:05:00Z"));
  }

  @Test
  void viewAndUploadLinksAreSignedDifferently() {
    String view = storage.viewLink("a.jpg", SignedLink.PHOTO_TTL).url();
    String upload = storage.uploadLink("a.jpg", SignedLink.PHOTO_TTL).url();

    assertThat(view).isNotEqualTo(upload);
  }

  @Test
  void exportLinksLiveFifteenMinutes() {
    assertThat(storage.viewLink("export.zip", SignedLink.EXPORT_TTL).url())
        .contains("X-Amz-Expires=900");
  }
}
