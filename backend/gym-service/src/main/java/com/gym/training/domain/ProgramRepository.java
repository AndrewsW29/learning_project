package com.gym.training.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface ProgramRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  /** What the caller asks for; null fields are not filtered on. */
  record Filter(UUID clientId, Boolean template, String status) {}

  /**
   * Whose programs a list shows: staff see templates and their clients', a client sees their own.
   */
  enum Scope {
    STAFF,
    CLIENT
  }

  /** Stores the program and its days in one transaction. */
  void add(Program program);

  /** A program with its days and lines, or empty when the gym has no such program. */
  Optional<Program> find(UUID gymId, UUID programId);

  /** Programs without their days, newest first; ask for one extra row. */
  List<Program> list(
      UUID gymId, UUID callerUserId, Scope scope, Filter filter, Cursor after, int limit);

  /** Stores the header fields. */
  void saveHeader(Program program);

  /** Replaces every day and line of the program in one transaction. */
  void replaceDays(Program program);

  /** Of these exercise ids, the ones the gym can use now (platform or its own, not retired). */
  Set<UUID> usableExercises(UUID gymId, Collection<UUID> exerciseIds);

  /** The muscles each exercise works. */
  Map<UUID, List<Exercise.MuscleLoad>> muscleLoads(Collection<UUID> exerciseIds);

  /** The weekly sets band of a training style, when it has one. */
  Optional<WeeklyVolume.Band> bandOf(UUID trainingStyleId);

  /** Whether the gym can use the training style (platform or its own). */
  boolean styleUsable(UUID gymId, UUID trainingStyleId);

  /**
   * The caller's membership in the gym: its id (the program's author) and whether it is a coach
   * one.
   */
  Optional<Author> authorOf(UUID gymId, UUID userId);

  /** A person's standing in the gym: [coach] is true for a gym admin or trainer. */
  record Author(UUID membershipId, boolean coach) {}
}
