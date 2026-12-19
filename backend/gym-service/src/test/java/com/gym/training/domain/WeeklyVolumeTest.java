package com.gym.training.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.gym.training.domain.Exercise.MuscleLoad;
import com.gym.training.domain.Program.Day;
import com.gym.training.domain.Program.Line;
import com.gym.training.domain.WeeklyVolume.Band;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class WeeklyVolumeTest {

  private static final UUID BENCH = UUID.randomUUID();
  private static final Map<UUID, List<MuscleLoad>> LOADS =
      Map.of(BENCH, List.of(new MuscleLoad(1, "primary"), new MuscleLoad(2, "secondary")));

  private static Day day(int week, int dayNo, int sets) {
    return new Day(
        UUID.randomUUID(),
        week,
        dayNo,
        "D",
        List.of(
            new Line(
                UUID.randomUUID(),
                BENCH,
                1,
                sets,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null)));
  }

  @Test
  void aPrimaryMuscleCountsEachSetAndASecondaryHalf() {
    var entries = WeeklyVolume.compute(List.of(day(1, 1, 6), day(1, 2, 6)), LOADS, Band.standard());

    assertThat(entries).extracting(WeeklyVolume.Entry::muscleId).containsExactly(1, 2);
    assertThat(entries.get(0).sets()).isEqualTo(12.0);
    assertThat(entries.get(1).sets()).isEqualTo(6.0);
  }

  @Test
  void theBandDecidesLowOkAndHighAtTheEdges() {
    assertThat(WeeklyVolume.status(9.5, Band.standard())).isEqualTo("low");
    assertThat(WeeklyVolume.status(10, Band.standard())).isEqualTo("ok");
    assertThat(WeeklyVolume.status(20, Band.standard())).isEqualTo("ok");
    assertThat(WeeklyVolume.status(20.5, Band.standard())).isEqualTo("high");
    assertThat(WeeklyVolume.status(6, new Band(4, 8))).isEqualTo("ok");
  }

  @Test
  void eachWeekIsCountedOnItsOwn() {
    var entries =
        WeeklyVolume.compute(List.of(day(1, 1, 4), day(2, 1, 12)), LOADS, Band.standard());

    assertThat(entries).extracting(WeeklyVolume.Entry::weekNo).containsExactly(1, 1, 2, 2);
    assertThat(entries.get(0).status()).isEqualTo("low");
    assertThat(entries.get(2).status()).isEqualTo("ok");
  }

  @Test
  void anExerciseWithNoKnownMusclesAddsNothing() {
    assertThat(WeeklyVolume.compute(List.of(day(1, 1, 5)), Map.of(), Band.standard())).isEmpty();
  }
}
