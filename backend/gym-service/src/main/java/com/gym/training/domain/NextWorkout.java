package com.gym.training.domain;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Which workout comes next in a program, and how long it takes. Pure rules, no storage. */
public final class NextWorkout {

  private static final int DEFAULT_REST_SEC = 90;
  private static final int SECONDS_PER_SET = 45;
  private static final int SECONDS_PER_MINUTE = 60;

  private NextWorkout() {}

  /** Days in training order: by week, then day of week. */
  public static List<Program.Day> inOrder(List<Program.Day> days) {
    return days.stream()
        .sorted(Comparator.comparingInt(Program.Day::weekNo).thenComparingInt(Program.Day::dayNo))
        .toList();
  }

  /**
   * The day after the one logged last, wrapping to the first; the first when nothing was logged
   * yet.
   */
  public static Optional<Program.Day> after(List<Program.Day> days, UUID lastLoggedDayId) {
    List<Program.Day> ordered = inOrder(days);
    if (ordered.isEmpty()) {
      return Optional.empty();
    }
    for (int i = 0; i < ordered.size(); i++) {
      if (ordered.get(i).id().equals(lastLoggedDayId)) {
        return Optional.of(ordered.get((i + 1) % ordered.size()));
      }
    }
    return Optional.of(ordered.get(0));
  }

  /** Training days in a program week: the days of its first week. */
  public static int plannedPerWeek(List<Program.Day> days) {
    return days.stream()
        .map(Program.Day::weekNo)
        .min(Integer::compare)
        .map(first -> (int) days.stream().filter(d -> d.weekNo() == first).count())
        .orElse(0);
  }

  /**
   * Minutes for a day: each set takes 45 seconds of work plus its rest (90 seconds when not set).
   */
  public static int estimatedMinutes(Program.Day day) {
    long seconds = 0;
    for (Program.Line line : day.lines()) {
      int rest = line.restSec() == null ? DEFAULT_REST_SEC : line.restSec();
      seconds += (long) line.sets() * (SECONDS_PER_SET + rest);
    }
    return (int) Math.round((double) seconds / SECONDS_PER_MINUTE);
  }
}
