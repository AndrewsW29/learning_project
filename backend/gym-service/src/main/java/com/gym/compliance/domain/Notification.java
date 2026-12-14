package com.gym.compliance.domain;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.UUID;

/** A message for one person in one gym. Shown in the in-app list and pushed to their phones. */
public record Notification(
    UUID id,
    UUID gymId,
    UUID userId,
    NotificationKind kind,
    String title,
    String body,
    String relatedType,
    UUID relatedId,
    Instant createdAt,
    Instant readAt) {

  public static Notification draft(
      UUID gymId,
      UUID userId,
      NotificationKind kind,
      String title,
      String body,
      String relatedType,
      UUID relatedId) {
    if (title == null || title.isBlank() || body == null || body.isBlank()) {
      throw DomainException.unprocessable("A notification needs a title and a body.");
    }
    return new Notification(
        UUID.randomUUID(),
        gymId,
        userId,
        kind,
        title,
        body,
        relatedType,
        relatedId,
        Instant.now(),
        null);
  }
}
