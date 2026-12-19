package com.gym.training.application;

import com.gym.training.domain.NextWorkout;
import com.gym.training.domain.Program;
import com.gym.training.domain.ProgramRepository;
import com.gym.training.domain.TodayPlan;
import com.gym.training.domain.TodayRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;
import java.util.UUID;

/**
 * The Today read: next workout, workouts this week, and whether missing clearance blocks training.
 */
@ApplicationScoped
public class TodayPlanService {

  private static final String READ = "client.today.read";

  private final ClientPort clients;
  private final ProgramRepository programs;
  private final TodayRepository today;
  private final Clock clock;

  @Inject
  public TodayPlanService(ClientPort clients, ProgramRepository programs, TodayRepository today) {
    this(clients, programs, today, Clock.systemUTC());
  }

  TodayPlanService(
      ClientPort clients, ProgramRepository programs, TodayRepository today, Clock clock) {
    this.clients = clients;
    this.programs = programs;
    this.today = today;
    this.clock = clock;
  }

  public TodayPlan of(UUID gymId, UUID clientId, UUID callerId) {
    clients.requireAccessAudited(gymId, clientId, callerId, READ);
    boolean blocked = clients.clearanceMissing(clientId);
    int done = today.workoutsSince(clientId, startOfWeek());
    Optional<Program> active =
        today.activeProgramId(clientId).flatMap(id -> programs.find(gymId, id));
    if (active.isEmpty()) {
      return new TodayPlan(clientId, blocked, null, null, done, 0);
    }
    Program program = active.get();
    UUID last = today.lastLoggedDay(clientId, program.id()).orElse(null);
    TodayPlan.NextDay next =
        NextWorkout.after(program.days(), last)
            .map(
                d ->
                    new TodayPlan.NextDay(
                        d.id(),
                        d.label(),
                        d.weekNo(),
                        d.dayNo(),
                        d.lines().size(),
                        NextWorkout.estimatedMinutes(d)))
            .orElse(null);
    return new TodayPlan(
        clientId,
        blocked,
        new TodayPlan.Today(program.id(), program.name()),
        next,
        done,
        NextWorkout.plannedPerWeek(program.days()));
  }

  /** Monday 00:00 UTC of the current week. */
  Instant startOfWeek() {
    return clock
        .instant()
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant();
  }
}
