package com.gym.training.domain;

import java.util.UUID;

/**
 * What a client should do now. [program] and [nextDay] are null when the coach has not assigned a
 * program.
 */
public record TodayPlan(
    UUID clientId,
    boolean blockedByClearance,
    Today program,
    NextDay nextDay,
    int workoutsDone,
    int workoutsPlanned) {

  /** The active program. */
  public record Today(UUID id, String name) {}

  /** The next planned workout. */
  public record NextDay(
      UUID programDayId,
      String label,
      int weekNo,
      int dayNo,
      int exerciseCount,
      int estimatedMinutes) {}
}
