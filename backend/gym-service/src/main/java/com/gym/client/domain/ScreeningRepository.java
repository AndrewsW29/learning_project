package com.gym.client.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScreeningRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  void add(Screening screening);

  Optional<Screening> find(UUID clientId, UUID screeningId);

  List<Screening> list(UUID clientId, Cursor after, int limit);

  /** The client's most recent screening, if any. */
  Optional<Screening> latest(UUID clientId);

  /** Stores the clearance fields of the screening. */
  void saveClearance(Screening screening);
}
