package com.gym.training.domain;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** What the Today read needs beyond the program itself. */
public interface TodayRepository {

  /** The client's active program id (the most recently changed one when several are active). */
  Optional<UUID> activeProgramId(UUID clientId);

  /** The program day of the client's latest workout in this program, if any. */
  Optional<UUID> lastLoggedDay(UUID clientId, UUID programId);

  /** Workouts the client started at or after [since]. */
  int workoutsSince(UUID clientId, Instant since);
}
