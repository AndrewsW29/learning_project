package com.gym.training.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Hard sets per muscle for each week of a program. A primary muscle counts each set once, a
 * secondary muscle half. The flag compares the total with a band (the training style's, or 10 to 20
 * when there is none) and never blocks saving.
 */
public final class WeeklyVolume {

  public static final int DEFAULT_MIN = 10;
  public static final int DEFAULT_MAX = 20;
  private static final double SECONDARY_WEIGHT = 0.5;

  /** The sets range that counts as enough but not too much. */
  public record Band(int min, int max) {

    public static Band standard() {
      return new Band(DEFAULT_MIN, DEFAULT_MAX);
    }
  }

  /** One muscle's total for one week. */
  public record Entry(int weekNo, int muscleId, double sets, String status) {}

  private WeeklyVolume() {}

  public static List<Entry> compute(
      List<Program.Day> days, Map<UUID, List<Exercise.MuscleLoad>> musclesOf, Band band) {
    Map<Integer, Map<Integer, Double>> perWeek = new HashMap<>();
    for (Program.Day day : days) {
      Map<Integer, Double> week = perWeek.computeIfAbsent(day.weekNo(), k -> new HashMap<>());
      for (Program.Line line : day.lines()) {
        for (Exercise.MuscleLoad load : musclesOf.getOrDefault(line.exerciseId(), List.of())) {
          double weight = "primary".equals(load.role()) ? 1.0 : SECONDARY_WEIGHT;
          week.merge(load.muscleId(), line.sets() * weight, Double::sum);
        }
      }
    }
    List<Entry> entries = new ArrayList<>();
    perWeek.forEach(
        (weekNo, week) ->
            week.forEach(
                (muscleId, sets) ->
                    entries.add(new Entry(weekNo, muscleId, sets, status(sets, band)))));
    entries.sort(Comparator.comparingInt(Entry::weekNo).thenComparingInt(Entry::muscleId));
    return entries;
  }

  static String status(double sets, Band band) {
    if (sets < band.min()) {
      return "low";
    }
    return sets > band.max() ? "high" : "ok";
  }
}
