package com.gym.training.domain;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface ExerciseRepository {

  /** Where the next page starts: A to Z by lower-cased name, then id. */
  record Cursor(String sortKey, UUID id) {}

  /** What the caller asks for; null fields are not filtered on. */
  record Filter(
      String query,
      String category,
      String movementPattern,
      String muscleCode,
      String equipmentCode,
      String difficulty,
      Set<String> hideContraindicatedFor) {}

  /** Active exercises visible to the gym (platform and its own), A to Z; ask for one extra row. */
  /** One exercise the gym can see (platform or its own), retired ones included. */
  Optional<Exercise> find(UUID gymId, UUID exerciseId);

  /** Stores a new exercise with its links; a name the gym already uses raises a conflict. */
  void add(Exercise exercise);

  /**
   * Stores the changed fields and replaces the links; a name the gym already uses raises a
   * conflict.
   */
  void save(Exercise exercise);

  List<Exercise> search(UUID gymId, Filter filter, Cursor after, int limit);
}
