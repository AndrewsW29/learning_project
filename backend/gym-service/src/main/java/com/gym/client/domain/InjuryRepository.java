package com.gym.client.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface InjuryRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  void add(Injury injury);

  /** A client's injuries, newest first; the caller asks for one extra row to know if more exist. */
  List<Injury> list(UUID clientId, Cursor after, int limit);

  Optional<Injury> find(UUID clientId, UUID injuryId);

  void save(Injury injury);

  /** Body regions of the injuries that are not resolved (active or recovering). */
  Set<String> activeRegions(UUID clientId);
}
