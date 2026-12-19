package com.gym.training.application;

import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.ExerciseRepository;
import com.gym.training.domain.ReferenceRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Creating, changing, retiring and cloning a gym's exercises. Platform exercises are read-only. */
@ApplicationScoped
public class ManageExercises {

  private static final int ALL = 10_000;

  private final ExerciseRepository exercises;
  private final ReferenceRepository reference;
  private final Clock clock;

  @Inject
  public ManageExercises(ExerciseRepository exercises, ReferenceRepository reference) {
    this(exercises, reference, Clock.systemUTC());
  }

  ManageExercises(ExerciseRepository exercises, ReferenceRepository reference, Clock clock) {
    this.exercises = exercises;
    this.reference = reference;
    this.clock = clock;
  }

  public Exercise create(UUID gymId, Exercise.Draft draft) {
    Exercise created = Exercise.create(gymId, draft, known(), null, clock.instant());
    exercises.add(created);
    return created;
  }

  public Exercise get(UUID gymId, UUID exerciseId) {
    return exercises
        .find(gymId, exerciseId)
        .orElseThrow(() -> DomainException.notFound("Resource not found."));
  }

  public Exercise update(UUID gymId, UUID exerciseId, Exercise.Edit edit) {
    Exercise updated = editable(gymId, exerciseId).change(edit, known(), clock.instant());
    exercises.save(updated);
    return updated;
  }

  public void retire(UUID gymId, UUID exerciseId) {
    exercises.save(editable(gymId, exerciseId).retired(clock.instant()));
  }

  public Exercise cloneOf(UUID gymId, UUID exerciseId, String name) {
    Exercise copy = get(gymId, exerciseId).cloneFor(gymId, name, clock.instant());
    exercises.add(copy);
    return copy;
  }

  private Exercise editable(UUID gymId, UUID exerciseId) {
    Exercise exercise = get(gymId, exerciseId);
    if (exercise.isPlatform()) {
      throw DomainException.forbidden("Platform exercises are read-only. Clone one to change it.");
    }
    return exercise;
  }

  private Exercise.KnownIds known() {
    Set<Integer> muscles =
        reference.muscles(0, ALL).stream()
            .map(ReferenceRepository.Muscle::id)
            .collect(Collectors.toSet());
    Set<Integer> equipment =
        reference.equipment(0, ALL).stream()
            .map(ReferenceRepository.Equipment::id)
            .collect(Collectors.toSet());
    return new Exercise.KnownIds(muscles, equipment);
  }
}
