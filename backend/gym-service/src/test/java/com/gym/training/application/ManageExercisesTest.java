package com.gym.training.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.Exercise.Draft;
import com.gym.training.domain.Exercise.MuscleLoad;
import com.gym.training.domain.ExerciseRepository;
import com.gym.training.domain.ReferenceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ManageExercisesTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();

  private final Map<UUID, Exercise> stored = new LinkedHashMap<>();

  private final ExerciseRepository exercises =
      new ExerciseRepository() {
        @Override
        public Optional<Exercise> find(UUID gymId, UUID exerciseId) {
          return Optional.ofNullable(stored.get(exerciseId));
        }

        @Override
        public void add(Exercise exercise) {
          stored.put(exercise.id(), exercise);
        }

        @Override
        public void save(Exercise exercise) {
          stored.put(exercise.id(), exercise);
        }

        @Override
        public List<Exercise> search(UUID gymId, Filter filter, Cursor after, int limit) {
          return List.copyOf(stored.values());
        }
      };

  private final ReferenceRepository reference =
      new ReferenceRepository() {
        @Override
        public List<Muscle> muscles(int afterId, int limit) {
          return List.of(new Muscle(1, "chest", "Chest", "chest"));
        }

        @Override
        public List<Equipment> equipment(int afterId, int limit) {
          return List.of(new Equipment(7, "barbell", "Barbell"));
        }
      };

  private final ManageExercises manage =
      new ManageExercises(exercises, reference, Clock.fixed(NOW, ZoneOffset.UTC));

  private static Draft draft(String name) {
    return new Draft(
        name,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        List.of(new MuscleLoad(1, "primary")),
        List.of(7),
        null);
  }

  private static Exercise.Edit rename(String name) {
    return new Exercise.Edit(
        Change.set(name),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep());
  }

  private Exercise platform() {
    Exercise e =
        Exercise.create(
            null,
            draft("Platform press"),
            new Exercise.KnownIds(java.util.Set.of(1), java.util.Set.of(7)),
            null,
            NOW);
    stored.put(e.id(), e);
    return e;
  }

  @Test
  void createStoresAGymExerciseAndRejectsUnknownMuscles() {
    Exercise created = manage.create(GYM, draft("Bench"));

    assertThat(stored).containsKey(created.id());
    assertThat(created.gymId()).isEqualTo(GYM);
    assertThatThrownBy(
            () ->
                manage.create(
                    GYM,
                    new Draft(
                        "X",
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        List.of(new MuscleLoad(99, "primary")),
                        null,
                        null)))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void updateAndRetireWorkOnAGymExercise() {
    Exercise created = manage.create(GYM, draft("Bench"));

    assertThat(manage.update(GYM, created.id(), rename("Press")).name()).isEqualTo("Press");
    manage.retire(GYM, created.id());

    assertThat(stored.get(created.id()).active()).isFalse();
    assertThat(manage.get(GYM, created.id()).active()).isFalse();
  }

  @Test
  void aPlatformExerciseCannotBeChangedOrRetiredButCanBeCloned() {
    Exercise platform = platform();

    assertThatThrownBy(() -> manage.update(GYM, platform.id(), rename("X")))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.FORBIDDEN));
    assertThatThrownBy(() -> manage.retire(GYM, platform.id())).isInstanceOf(DomainException.class);

    Exercise copy = manage.cloneOf(GYM, platform.id(), null);
    assertThat(copy.gymId()).isEqualTo(GYM);
    assertThat(copy.clonedFrom()).isEqualTo(platform.id());
    assertThat(stored).containsKey(copy.id());
  }

  @Test
  void aMissingExerciseIsNotFound() {
    assertThatThrownBy(() -> manage.get(GYM, UUID.randomUUID()))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> manage.cloneOf(GYM, UUID.randomUUID(), null))
        .isInstanceOf(DomainException.class);
  }
}
