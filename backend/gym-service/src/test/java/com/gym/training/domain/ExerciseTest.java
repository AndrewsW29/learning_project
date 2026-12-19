package com.gym.training.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise.Contraindication;
import com.gym.training.domain.Exercise.Draft;
import com.gym.training.domain.Exercise.Edit;
import com.gym.training.domain.Exercise.KnownIds;
import com.gym.training.domain.Exercise.MuscleLoad;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ExerciseTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();
  private static final KnownIds KNOWN = new KnownIds(Set.of(1, 2), Set.of(7));

  private static Draft draft(String name, List<MuscleLoad> muscles) {
    return new Draft(
        name, null, null, null, null, null, null, "  ", null, null, muscles, null, null);
  }

  private static List<MuscleLoad> chest() {
    return List.of(new MuscleLoad(1, "primary"), new MuscleLoad(2, "secondary"));
  }

  private static Exercise exercise() {
    return Exercise.create(GYM, draft("  Bench  ", chest()), KNOWN, null, NOW);
  }

  private static Edit nothing() {
    return new Edit(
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
        Change.keep(),
        Change.keep());
  }

  private static void assertInvalid(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.field()).isEqualTo(field));
  }

  @Test
  void aNewExerciseIsTrimmedAndTakesDefaults() {
    Exercise e = exercise();

    assertThat(e.name()).isEqualTo("Bench");
    assertThat(e.category()).isEqualTo("strength");
    assertThat(e.movementPattern()).isEqualTo("other");
    assertThat(e.loggingType()).isEqualTo("weight_reps");
    assertThat(e.difficulty()).isEqualTo("beginner");
    assertThat(e.instructions()).isNull();
    assertThat(e.active()).isTrue();
    assertThat(e.isPlatform()).isFalse();
    assertThat(Exercise.create(null, draft("X", chest()), KNOWN, null, NOW).isPlatform()).isTrue();
  }

  @Test
  void musclesNeedAPrimaryAndMustBeKnownAndUnique() {
    assertInvalid(() -> Exercise.create(GYM, draft("X", null), KNOWN, null, NOW), "muscles");
    assertInvalid(
        () ->
            Exercise.create(
                GYM, draft("X", List.of(new MuscleLoad(1, "secondary"))), KNOWN, null, NOW),
        "muscles");
    assertInvalid(
        () ->
            Exercise.create(
                GYM, draft("X", List.of(new MuscleLoad(99, "primary"))), KNOWN, null, NOW),
        "muscles");
    assertInvalid(
        () ->
            Exercise.create(
                GYM,
                draft("X", List.of(new MuscleLoad(1, "primary"), new MuscleLoad(1, "secondary"))),
                KNOWN,
                null,
                NOW),
        "muscles");
    assertInvalid(
        () -> Exercise.create(GYM, draft("X", List.of(new MuscleLoad(1, null))), KNOWN, null, NOW),
        "muscles");
  }

  @Test
  void fieldsAreChecked() {
    assertInvalid(() -> Exercise.create(GYM, draft(" ", chest()), KNOWN, null, NOW), "name");
    assertInvalid(
        () ->
            Exercise.create(
                GYM,
                new Draft(
                    "X", "dance", null, null, null, null, null, null, null, null, chest(), null,
                    null),
                KNOWN,
                null,
                NOW),
        "category");
    assertInvalid(
        () ->
            Exercise.create(
                GYM,
                new Draft(
                    "X", null, null, "weird", null, null, null, null, null, null, chest(), null,
                    null),
                KNOWN,
                null,
                NOW),
        "mechanics");
    assertInvalid(
        () ->
            Exercise.create(
                GYM,
                new Draft(
                    "X", null, null, null, null, null, null, null, "ftp://v", null, chest(), null,
                    null),
                KNOWN,
                null,
                NOW),
        "video_url");
    assertInvalid(
        () ->
            Exercise.create(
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
                    chest(),
                    List.of(9),
                    null),
                KNOWN,
                null,
                NOW),
        "equipment_ids");
    assertInvalid(
        () ->
            Exercise.create(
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
                    chest(),
                    null,
                    List.of(new Contraindication("toe", null))),
                KNOWN,
                null,
                NOW),
        "contraindications");
    assertInvalid(
        () ->
            Exercise.create(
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
                    chest(),
                    null,
                    List.of(new Contraindication("knee", null), new Contraindication("knee", "x"))),
                KNOWN,
                null,
                NOW),
        "contraindications");
  }

  @Test
  void aChangeKeepsWhatIsNotSentAndReplacesTheListsThatAre() {
    Exercise e = exercise();
    Edit edit =
        new Edit(
            Change.set("Press"),
            Change.keep(),
            Change.keep(),
            Change.set("compound"),
            Change.set(true),
            Change.keep(),
            Change.set("advanced"),
            Change.set("Brace"),
            Change.keep(),
            Change.keep(),
            Change.set(List.of(new MuscleLoad(2, "primary"))),
            Change.set(List.of(7, 7)),
            Change.set(List.of(new Contraindication("knee", "Careful"))));

    Exercise changed = e.change(edit, KNOWN, NOW.plusSeconds(60));

    assertThat(changed.id()).isEqualTo(e.id());
    assertThat(changed.name()).isEqualTo("Press");
    assertThat(changed.mechanics()).isEqualTo("compound");
    assertThat(changed.unilateral()).isTrue();
    assertThat(changed.difficulty()).isEqualTo("advanced");
    assertThat(changed.category()).isEqualTo("strength");
    assertThat(changed.muscles()).containsExactly(new MuscleLoad(2, "primary"));
    assertThat(changed.equipmentIds()).containsExactly(7);
    assertThat(changed.contraindications()).hasSize(1);
    assertThat(changed.updatedAt()).isEqualTo(NOW.plusSeconds(60));
    assertThat(changed.createdAt()).isEqualTo(NOW);
    assertThat(e.change(nothing(), KNOWN, NOW).muscles()).isEqualTo(e.muscles());
  }

  @Test
  void aChangeIsCheckedLikeACreate() {
    Exercise e = exercise();
    Edit noPrimary =
        new Edit(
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
            Change.set(List.of()),
            Change.keep(),
            Change.keep());
    Edit blankName =
        new Edit(
            Change.set(" "),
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

    assertInvalid(() -> e.change(noPrimary, KNOWN, NOW), "muscles");
    assertInvalid(() -> e.change(blankName, KNOWN, NOW), "name");
  }

  @Test
  void retiringKeepsEverythingButTheActiveFlag() {
    Exercise e = exercise();

    Exercise retired = e.retired(NOW.plusSeconds(5));

    assertThat(retired.active()).isFalse();
    assertThat(retired.muscles()).isEqualTo(e.muscles());
    assertThat(retired.name()).isEqualTo(e.name());
  }

  @Test
  void aCloneRemembersItsSourceAndGetsACopyNameOrTheGivenOne() {
    Exercise e = exercise();
    UUID other = UUID.randomUUID();

    Exercise copy = e.cloneFor(other, null, NOW);
    Exercise named = e.cloneFor(other, " My bench ", NOW);

    assertThat(copy.id()).isNotEqualTo(e.id());
    assertThat(copy.gymId()).isEqualTo(other);
    assertThat(copy.clonedFrom()).isEqualTo(e.id());
    assertThat(copy.name()).isEqualTo("Bench (copy)");
    assertThat(copy.muscles()).isEqualTo(e.muscles());
    assertThat(named.name()).isEqualTo("My bench");
    assertInvalid(() -> e.cloneFor(other, " ", NOW), "name");
  }
}
