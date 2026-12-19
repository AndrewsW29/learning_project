package com.gym.identity.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GymRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  /** Creates the gym and invites its first admin; a taken slug raises a conflict. */
  void open(Gym gym, String firstAdminEmail);

  /** Gyms newest first; the caller asks for one extra row to know if more exist. */
  List<Gym> list(String query, Cursor after, int limit);

  Optional<Gym> find(UUID id);

  void save(Gym gym);

  /** Soft-deletes the gym; false when it was not there. */
  boolean softDelete(UUID id, Instant when);
}
