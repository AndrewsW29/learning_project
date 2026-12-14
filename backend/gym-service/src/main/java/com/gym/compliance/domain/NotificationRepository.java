package com.gym.compliance.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  void append(Notification notification);

  /**
   * One person's notifications, newest first; the caller asks for one extra row to know if more
   * exist.
   */
  List<Notification> list(UUID userId, boolean unreadOnly, Cursor after, int limit);

  /**
   * Marks one of this person's notifications read; the first read time is kept. Empty if it is not
   * theirs.
   */
  Optional<Notification> markRead(UUID userId, UUID id);
}
