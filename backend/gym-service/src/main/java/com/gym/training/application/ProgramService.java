package com.gym.training.application;

import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.Program;
import com.gym.training.domain.ProgramRepository;
import com.gym.training.domain.ReferenceRepository;
import com.gym.training.domain.WeeklyVolume;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Building programs: header, days and lines, with weekly volume feedback. Roles are checked at the
 * API.
 */
@ApplicationScoped
public class ProgramService {

  /** One muscle's weekly total with its name, for display. */
  public record VolumeRow(
      int weekNo, int muscleId, String code, String name, double sets, String status) {}

  /** A program with the volume feedback computed from its days. */
  public record Detailed(Program program, List<VolumeRow> weeklyVolume) {}

  private static final int ALL_MUSCLES = 10_000;

  private final ProgramRepository programs;
  private final ReferenceRepository reference;
  private final ClientPort clients;
  private final Clock clock;

  @Inject
  public ProgramService(
      ProgramRepository programs, ReferenceRepository reference, ClientPort clients) {
    this(programs, reference, clients, Clock.systemUTC());
  }

  ProgramService(
      ProgramRepository programs, ReferenceRepository reference, ClientPort clients, Clock clock) {
    this.programs = programs;
    this.reference = reference;
    this.clients = clients;
    this.clock = clock;
  }

  public Detailed create(UUID gymId, UUID callerId, Program.Draft draft, List<Program.Day> days) {
    if (draft.clientId() != null) {
      clients.requireAccess(draft.clientId(), callerId);
    }
    checkStyle(gymId, draft.trainingStyleId());
    Program program =
        Program.create(
            gymId,
            programs
                .authorOf(gymId, callerId)
                .map(ProgramRepository.Author::membershipId)
                .orElse(null),
            draft,
            clock.instant());
    requireClearanceToActivate(program, program.status());
    program = program.withDays(days, programs.usableExercises(gymId, idsOf(days)), clock.instant());
    programs.add(program);
    return detail(program);
  }

  public Detailed get(UUID gymId, UUID programId, UUID callerId) {
    return detail(visible(gymId, programId, callerId));
  }

  public List<Program> list(
      UUID gymId,
      UUID callerId,
      ProgramRepository.Filter filter,
      ProgramRepository.Cursor after,
      int limit) {
    ProgramRepository.Scope scope =
        isCoach(gymId, callerId) ? ProgramRepository.Scope.STAFF : ProgramRepository.Scope.CLIENT;
    if (filter.status() != null
        && !Set.of("draft", "active", "archived").contains(filter.status())) {
      throw DomainException.badRequest("Unknown status: " + filter.status() + ".");
    }
    if (filter.clientId() != null && scope == ProgramRepository.Scope.STAFF) {
      clients.requireAccess(filter.clientId(), callerId);
    }
    return programs.list(gymId, callerId, scope, filter, after, limit);
  }

  public Detailed update(UUID gymId, UUID programId, UUID callerId, Program.Edit edit) {
    Program current = editable(gymId, programId, callerId);
    checkStyle(gymId, edit.trainingStyleId().sent() ? edit.trainingStyleId().value() : null);
    Program updated = current.change(edit, clock.instant());
    if (!current.isActive()) {
      requireClearanceToActivate(updated, updated.status());
    }
    programs.saveHeader(updated);
    return detail(updated);
  }

  public Detailed replaceDays(UUID gymId, UUID programId, UUID callerId, List<Program.Day> days) {
    Program updated =
        editable(gymId, programId, callerId)
            .withDays(days, programs.usableExercises(gymId, idsOf(days)), clock.instant());
    programs.replaceDays(updated);
    return detail(updated);
  }

  /**
   * Copies a program as a draft: for a client when [targetClientId] is given, otherwise as a
   * template. The copy has its own days and lines, so editing it never changes the source. A client
   * who still needs clearance cannot be given a program.
   */
  public Detailed cloneProgram(
      UUID gymId, UUID programId, UUID callerId, UUID targetClientId, String name) {
    Program source = visible(gymId, programId, callerId);
    if (targetClientId != null) {
      clients.requireAccess(targetClientId, callerId);
      if (clients.clearanceMissing(targetClientId)) {
        throw DomainException.invalidField(
            "client_id", "This client needs a doctor's clearance before they can get a program.");
      }
    }
    UUID author =
        programs.authorOf(gymId, callerId).map(ProgramRepository.Author::membershipId).orElse(null);
    Program copy = source.cloneFor(targetClientId, name, author, clock.instant());
    programs.add(copy);
    return detail(copy);
  }

  /** Reads a program the caller may see; anything else looks like it does not exist. */
  private Program visible(UUID gymId, UUID programId, UUID callerId) {
    Program program = find(gymId, programId);
    if (program.template()) {
      if (!isCoach(gymId, callerId)) {
        throw notFound();
      }
      return program;
    }
    boolean self = clients.requireAccess(program.clientId(), callerId);
    if (self && Program.DRAFT.equals(program.status())) {
      throw notFound();
    }
    return program;
  }

  private boolean isCoach(UUID gymId, UUID callerId) {
    return programs.authorOf(gymId, callerId).map(ProgramRepository.Author::coach).orElse(false);
  }

  /** A program staff may change: clients never edit their own program. */
  private Program editable(UUID gymId, UUID programId, UUID callerId) {
    Program program = find(gymId, programId);
    if (!program.template() && clients.requireAccess(program.clientId(), callerId)) {
      throw DomainException.forbidden("Only your coach can change your program.");
    }
    return program;
  }

  private Program find(UUID gymId, UUID programId) {
    return programs.find(gymId, programId).orElseThrow(ProgramService::notFound);
  }

  private void requireClearanceToActivate(Program program, String status) {
    if (Program.ACTIVE.equals(status)
        && program.clientId() != null
        && clients.clearanceMissing(program.clientId())) {
      throw DomainException.invalidField(
          "status", "This client needs a doctor's clearance before a program can start.");
    }
  }

  private void checkStyle(UUID gymId, UUID styleId) {
    if (styleId != null && !programs.styleUsable(gymId, styleId)) {
      throw DomainException.invalidField(
          "training_style_id", "That training style is not available.");
    }
  }

  private Detailed detail(Program program) {
    Set<UUID> ids = program.exerciseIds();
    Map<UUID, List<Exercise.MuscleLoad>> loads =
        ids.isEmpty() ? Map.of() : programs.muscleLoads(ids);
    WeeklyVolume.Band band =
        Optional.ofNullable(program.trainingStyleId())
            .flatMap(programs::bandOf)
            .orElse(WeeklyVolume.Band.standard());
    Map<Integer, ReferenceRepository.Muscle> names =
        reference.muscles(0, ALL_MUSCLES).stream()
            .collect(Collectors.toMap(ReferenceRepository.Muscle::id, Function.identity()));
    List<VolumeRow> rows =
        WeeklyVolume.compute(program.days(), loads, band).stream()
            .map(
                e -> {
                  ReferenceRepository.Muscle m = names.get(e.muscleId());
                  return new VolumeRow(
                      e.weekNo(),
                      e.muscleId(),
                      m == null ? "" : m.code(),
                      m == null ? "" : m.name(),
                      e.sets(),
                      e.status());
                })
            .toList();
    return new Detailed(program, rows);
  }

  private static Set<UUID> idsOf(List<Program.Day> days) {
    return days.stream()
        .flatMap(d -> d.lines().stream())
        .map(Program.Line::exerciseId)
        .collect(Collectors.toSet());
  }

  private static DomainException notFound() {
    return DomainException.notFound("Resource not found.");
  }
}
