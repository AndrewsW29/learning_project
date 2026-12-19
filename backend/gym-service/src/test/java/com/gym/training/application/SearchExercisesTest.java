package com.gym.training.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import com.gym.training.application.SearchExercises.Query;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.ExerciseRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SearchExercisesTest {

  private static final UUID GYM = UUID.randomUUID();
  private static final UUID CALLER = UUID.randomUUID();
  private static final UUID CLIENT = UUID.randomUUID();

  private ExerciseRepository.Filter seen;
  private ExerciseRepository.Cursor seenCursor;

  private final ExerciseRepository exercises =
      new ExerciseRepository() {
        @Override
        public java.util.Optional<Exercise> find(UUID gymId, UUID exerciseId) {
          return java.util.Optional.empty();
        }

        @Override
        public void add(Exercise exercise) {}

        @Override
        public void save(Exercise exercise) {}

        @Override
        public List<Exercise> search(UUID gymId, Filter filter, Cursor after, int limit) {
          seen = filter;
          seenCursor = after;
          return List.of();
        }
      };

  private final ClientSafety safety =
      (gymId, clientId, callerId) -> {
        if (!clientId.equals(CLIENT)) {
          throw DomainException.notFound("Resource not found.");
        }
        return Set.of("shoulder");
      };

  private final SearchExercises search = new SearchExercises(exercises, safety);

  private static Query query(String text, String category, UUID client) {
    return new Query(text, category, null, " ", null, null, client);
  }

  @Test
  void blankFiltersAreDropped() {
    search.search(GYM, CALLER, query("  ", null, null), null, 10);

    assertThat(seen.query()).isNull();
    assertThat(seen.muscleCode()).isNull();
    assertThat(seen.hideContraindicatedFor()).isEmpty();
  }

  @Test
  void aClientWithInjuriesHidesWhatLoadsThem() {
    search.search(
        GYM,
        CALLER,
        query("bench", "strength", CLIENT),
        new ExerciseRepository.Cursor("a", CLIENT),
        10);

    assertThat(seen.query()).isEqualTo("bench");
    assertThat(seen.hideContraindicatedFor()).containsExactly("shoulder");
    assertThat(seenCursor.sortKey()).isEqualTo("a");
  }

  @Test
  void aClientTheCallerCannotSeeIsNotFound() {
    assertThatThrownBy(
            () -> search.search(GYM, CALLER, query(null, null, UUID.randomUUID()), null, 10))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void unknownCategoriesPatternsAndDifficultiesAreRejected() {
    assertThatThrownBy(() -> search.search(GYM, CALLER, query(null, "dance", null), null, 10))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.BAD_REQUEST));
    assertThatThrownBy(
            () ->
                search.search(
                    GYM, CALLER, new Query(null, null, "fly", null, null, null, null), null, 10))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(
            () ->
                search.search(
                    GYM, CALLER, new Query(null, null, null, null, null, "elite", null), null, 10))
        .isInstanceOf(DomainException.class);
  }
}
