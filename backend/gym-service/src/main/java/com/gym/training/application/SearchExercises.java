package com.gym.training.application;

import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.ExerciseRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** The exercise library, optionally without the movements that load a client's injured areas. */
@ApplicationScoped
public class SearchExercises {

  private static final Set<String> CATEGORIES =
      Set.of("strength", "cardio", "mobility", "plyometric");
  private static final Set<String> PATTERNS =
      Set.of("squat", "hinge", "push", "pull", "carry", "lunge", "core", "other");
  private static final Set<String> DIFFICULTIES = Set.of("beginner", "intermediate", "advanced");

  /** What the caller typed; [safeForClientId] hides what the client's injuries rule out. */
  public record Query(
      String text,
      String category,
      String movementPattern,
      String muscleCode,
      String equipmentCode,
      String difficulty,
      UUID safeForClientId) {}

  private final ExerciseRepository exercises;
  private final ClientSafety safety;

  public SearchExercises(ExerciseRepository exercises, ClientSafety safety) {
    this.exercises = exercises;
    this.safety = safety;
  }

  public List<Exercise> search(
      UUID gymId, UUID callerId, Query query, ExerciseRepository.Cursor after, int limit) {
    oneOf("category", query.category(), CATEGORIES);
    oneOf("movement_pattern", query.movementPattern(), PATTERNS);
    oneOf("difficulty", query.difficulty(), DIFFICULTIES);
    Set<String> hidden =
        query.safeForClientId() == null
            ? Set.of()
            : safety.activeInjuryRegions(gymId, query.safeForClientId(), callerId);
    var filter =
        new ExerciseRepository.Filter(
            blankToNull(query.text()),
            query.category(),
            query.movementPattern(),
            blankToNull(query.muscleCode()),
            blankToNull(query.equipmentCode()),
            query.difficulty(),
            hidden);
    return exercises.search(gymId, filter, after, limit);
  }

  private static void oneOf(String name, String value, Set<String> allowed) {
    if (value != null && !allowed.contains(value)) {
      throw DomainException.badRequest("Unknown " + name + ": " + value + ".");
    }
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
