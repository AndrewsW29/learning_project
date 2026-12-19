package com.gym.training.domain;

import java.util.List;

/** Muscles and equipment: reference data shared by every gym. */
public interface ReferenceRepository {

  record Muscle(int id, String code, String name, String muscleGroup) {}

  record Equipment(int id, String code, String name) {}

  /** Muscles with an id greater than [afterId], by id; ask for one extra row. */
  List<Muscle> muscles(int afterId, int limit);

  List<Equipment> equipment(int afterId, int limit);
}
