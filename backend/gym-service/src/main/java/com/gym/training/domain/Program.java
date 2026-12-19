package com.gym.training.domain;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A training plan: days and exercise lines, either a template or assigned to one client. */
public record Program(
    UUID id,
    UUID gymId,
    UUID clientId,
    String name,
    String goalType,
    UUID trainingStyleId,
    Integer weeks,
    boolean template,
    UUID clonedFrom,
    String status,
    LocalDate startDate,
    UUID createdBy,
    Instant createdAt,
    Instant updatedAt,
    List<Day> days) {

  public static final String DRAFT = "draft";
  public static final String ACTIVE = "active";
  public static final String ARCHIVED = "archived";

  private static final int MIN_WEEKS = 1;
  private static final int MAX_WEEKS = 52;
  private static final int MAX_DAY_NO = 7;
  private static final double MAX_RIR = 5;
  private static final Set<String> STATUSES = Set.of(DRAFT, ACTIVE, ARCHIVED);
  private static final Set<String> GOALS =
      Set.of("strength", "bulk", "cut", "recomp", "endurance", "power", "general_health");

  /** One training day of one week. */
  public record Day(UUID id, int weekNo, int dayNo, String label, List<Line> lines) {}

  /** One exercise in a day, with its sets, reps, effort and rest. */
  public record Line(
      UUID id,
      UUID exerciseId,
      int position,
      int sets,
      Integer repMin,
      Integer repMax,
      Double targetRir,
      Integer restSec,
      String tempo,
      Integer supersetGroup,
      Map<String, Object> progressionRule,
      String notes) {}

  /** What a coach supplies for a new program. */
  public record Draft(
      String name,
      UUID clientId,
      Boolean template,
      String goalType,
      UUID trainingStyleId,
      Integer weeks,
      String status,
      LocalDate startDate) {}

  /** A partial update of the program header. */
  public record Edit(
      Change<String> name,
      Change<String> goalType,
      Change<UUID> trainingStyleId,
      Change<Integer> weeks,
      Change<String> status,
      Change<LocalDate> startDate) {}

  public static Program create(UUID gymId, UUID createdBy, Draft d, Instant now) {
    boolean template = d.template() == null ? d.clientId() == null : d.template();
    if (template != (d.clientId() == null)) {
      throw DomainException.invalidField(
          "is_template", "A template has no client, and a program for a client is not a template.");
    }
    return new Program(
        UUID.randomUUID(),
        gymId,
        d.clientId(),
        name(d.name()),
        goal(d.goalType()),
        d.trainingStyleId(),
        weeks(d.weeks()),
        template,
        null,
        status(d.status() == null ? DRAFT : d.status()),
        d.startDate(),
        createdBy,
        now,
        now,
        List.of());
  }

  public Program change(Edit e, Instant now) {
    return new Program(
        id,
        gymId,
        clientId,
        name(e.name().or(name)),
        goal(e.goalType().or(goalType)),
        e.trainingStyleId().or(trainingStyleId),
        weeks(e.weeks().or(weeks)),
        template,
        clonedFrom,
        status(e.status().or(status)),
        e.startDate().or(startDate),
        createdBy,
        createdAt,
        now,
        days);
  }

  /** The days replaced as one unit. Every exercise must be one the gym can use. */
  public Program withDays(List<Day> newDays, Set<UUID> usableExercises, Instant now) {
    validate(newDays, usableExercises);
    return new Program(
        id,
        gymId,
        clientId,
        name,
        goalType,
        trainingStyleId,
        weeks,
        template,
        clonedFrom,
        status,
        startDate,
        createdBy,
        createdAt,
        now,
        List.copyOf(newDays));
  }

  /** A copy for a client (or as a template when the client is null), not yet active. */
  public Program cloneFor(UUID targetClient, String newName, UUID by, Instant now) {
    List<Day> copy = new ArrayList<>();
    for (Day d : days) {
      List<Line> lines = new ArrayList<>();
      for (Line l : d.lines()) {
        lines.add(
            new Line(
                UUID.randomUUID(),
                l.exerciseId(),
                l.position(),
                l.sets(),
                l.repMin(),
                l.repMax(),
                l.targetRir(),
                l.restSec(),
                l.tempo(),
                l.supersetGroup(),
                l.progressionRule(),
                l.notes()));
      }
      copy.add(new Day(UUID.randomUUID(), d.weekNo(), d.dayNo(), d.label(), List.copyOf(lines)));
    }
    return new Program(
        UUID.randomUUID(),
        gymId,
        targetClient,
        newName == null ? name : name(newName),
        goalType,
        trainingStyleId,
        weeks,
        targetClient == null,
        id,
        DRAFT,
        null,
        by,
        now,
        now,
        List.copyOf(copy));
  }

  public boolean isActive() {
    return ACTIVE.equals(status);
  }

  /** Every exercise id used by the program's lines. */
  public Set<UUID> exerciseIds() {
    Set<UUID> ids = new HashSet<>();
    days.forEach(d -> d.lines().forEach(l -> ids.add(l.exerciseId())));
    return ids;
  }

  private void validate(List<Day> newDays, Set<UUID> usable) {
    Set<String> seen = new HashSet<>();
    int dayIndex = 0;
    for (Day d : newDays) {
      dayIndex++;
      String where = "Day " + dayIndex + ": ";
      if (d.label() == null || d.label().isBlank()) {
        throw days(where + "give the day a label.");
      }
      if (d.dayNo() < 1 || d.dayNo() > MAX_DAY_NO) {
        throw days(where + "day_no is between 1 and 7.");
      }
      if (d.weekNo() < 1 || (weeks != null && d.weekNo() > weeks)) {
        throw days(where + "week_no is between 1 and the number of weeks of the program.");
      }
      if (!seen.add(d.weekNo() + "-" + d.dayNo())) {
        throw days(where + "that week and day already exist.");
      }
      validateLines(where, d.lines(), usable);
    }
  }

  private static void validateLines(String where, List<Line> lines, Set<UUID> usable) {
    Set<Integer> positions = new HashSet<>();
    for (Line l : lines) {
      String at = where + "line " + l.position() + ": ";
      if (l.position() < 1 || !positions.add(l.position())) {
        throw days(at + "position starts at 1 and appears once.");
      }
      if (!usable.contains(l.exerciseId())) {
        throw days(at + "that exercise is not in the library or is retired.");
      }
      if (l.sets() < 1) {
        throw days(at + "sets is at least 1.");
      }
      if ((l.repMin() != null && l.repMin() < 1) || (l.repMax() != null && l.repMax() < 1)) {
        throw days(at + "reps are at least 1.");
      }
      if (l.repMin() != null && l.repMax() != null && l.repMin() > l.repMax()) {
        throw days(at + "rep_min cannot be above rep_max.");
      }
      if (l.targetRir() != null && (l.targetRir() < 0 || l.targetRir() > MAX_RIR)) {
        throw days(at + "target_rir is between 0 and 5.");
      }
      if (l.restSec() != null && l.restSec() < 0) {
        throw days(at + "rest cannot be negative.");
      }
    }
  }

  private static DomainException days(String message) {
    return DomainException.invalidField("days", message);
  }

  private static String name(String value) {
    if (value == null || value.isBlank()) {
      throw DomainException.invalidField("name", "The program needs a name.");
    }
    return value.strip();
  }

  private static String goal(String value) {
    if (value != null && !GOALS.contains(value)) {
      throw DomainException.invalidField(
          "goal_type", "Choose one of: " + String.join(", ", GOALS) + ".");
    }
    return value;
  }

  private static Integer weeks(Integer value) {
    if (value != null && (value < MIN_WEEKS || value > MAX_WEEKS)) {
      throw DomainException.invalidField("weeks", "Weeks is between 1 and 52.");
    }
    return value;
  }

  private static String status(String value) {
    if (value == null || !STATUSES.contains(value)) {
      throw DomainException.invalidField("status", "The status is draft, active or archived.");
    }
    return value;
  }
}
