package com.gym.training.domain;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A movement in the library: platform-wide (no gym) or owned by one gym. */
public record Exercise(
    UUID id,
    UUID gymId,
    String name,
    String category,
    String movementPattern,
    String mechanics,
    boolean unilateral,
    String loggingType,
    String difficulty,
    String instructions,
    String videoUrl,
    UUID clonedFrom,
    boolean active,
    Instant createdAt,
    Instant updatedAt,
    List<MuscleLoad> muscles,
    List<Integer> equipmentIds,
    List<Contraindication> contraindications) {

  private static final Set<String> CATEGORIES =
      Set.of("strength", "cardio", "mobility", "plyometric");
  private static final Set<String> PATTERNS =
      Set.of("squat", "hinge", "push", "pull", "carry", "lunge", "core", "other");
  private static final Set<String> MECHANICS = Set.of("compound", "isolation");
  private static final Set<String> LOGGING =
      Set.of("weight_reps", "reps_only", "time", "distance_time");
  private static final Set<String> DIFFICULTIES = Set.of("beginner", "intermediate", "advanced");
  private static final Set<String> ROLES = Set.of("primary", "secondary");
  private static final Set<String> REGIONS =
      Set.of(
          "neck",
          "shoulder",
          "elbow",
          "wrist",
          "chest",
          "upper_back",
          "lower_back",
          "core",
          "hip",
          "knee",
          "ankle");
  private static final String PRIMARY = "primary";

  /** The ids that exist in the reference tables, used to check the links of an exercise. */
  public record KnownIds(Set<Integer> muscles, Set<Integer> equipment) {}

  /** What a coach supplies for a new exercise; omitted choices take their defaults. */
  public record Draft(
      String name,
      String category,
      String movementPattern,
      String mechanics,
      Boolean unilateral,
      String loggingType,
      String difficulty,
      String instructions,
      String videoUrl,
      Boolean active,
      List<MuscleLoad> muscles,
      List<Integer> equipmentIds,
      List<Contraindication> contraindications) {}

  /**
   * A partial update: fields that are not sent stay as they are; lists that are sent replace the
   * old ones.
   */
  public record Edit(
      Change<String> name,
      Change<String> category,
      Change<String> movementPattern,
      Change<String> mechanics,
      Change<Boolean> unilateral,
      Change<String> loggingType,
      Change<String> difficulty,
      Change<String> instructions,
      Change<String> videoUrl,
      Change<Boolean> active,
      Change<List<MuscleLoad>> muscles,
      Change<List<Integer>> equipmentIds,
      Change<List<Contraindication>> contraindications) {}

  /** Platform exercises belong to nobody and cannot be edited, only cloned. */
  public boolean isPlatform() {
    return gymId == null;
  }

  public static Exercise create(UUID gymId, Draft d, KnownIds known, UUID clonedFrom, Instant now) {
    return new Exercise(
        UUID.randomUUID(),
        gymId,
        name(d.name()),
        oneOf("category", d.category(), CATEGORIES, "strength"),
        oneOf("movement_pattern", d.movementPattern(), PATTERNS, "other"),
        optionalOneOf("mechanics", d.mechanics(), MECHANICS),
        Boolean.TRUE.equals(d.unilateral()),
        oneOf("logging_type", d.loggingType(), LOGGING, "weight_reps"),
        oneOf("difficulty", d.difficulty(), DIFFICULTIES, "beginner"),
        blankToNull(d.instructions()),
        videoUrl(d.videoUrl()),
        clonedFrom,
        d.active() == null || d.active(),
        now,
        now,
        muscles(d.muscles(), known),
        equipment(d.equipmentIds(), known),
        contraindications(d.contraindications()));
  }

  public Exercise change(Edit e, KnownIds known, Instant now) {
    return new Exercise(
        id,
        gymId,
        name(e.name().or(name)),
        oneOf("category", e.category().or(category), CATEGORIES, null),
        oneOf("movement_pattern", e.movementPattern().or(movementPattern), PATTERNS, null),
        optionalOneOf("mechanics", e.mechanics().or(mechanics), MECHANICS),
        e.unilateral().or(unilateral),
        oneOf("logging_type", e.loggingType().or(loggingType), LOGGING, null),
        oneOf("difficulty", e.difficulty().or(difficulty), DIFFICULTIES, null),
        blankToNull(e.instructions().or(instructions)),
        videoUrl(e.videoUrl().or(videoUrl)),
        clonedFrom,
        e.active().or(active),
        createdAt,
        now,
        e.muscles().sent() ? muscles(e.muscles().value(), known) : muscles,
        e.equipmentIds().sent() ? equipment(e.equipmentIds().value(), known) : equipmentIds,
        e.contraindications().sent()
            ? contraindications(e.contraindications().value())
            : contraindications);
  }

  public Exercise retired(Instant now) {
    return new Exercise(
        id,
        gymId,
        name,
        category,
        movementPattern,
        mechanics,
        unilateral,
        loggingType,
        difficulty,
        instructions,
        videoUrl,
        clonedFrom,
        false,
        createdAt,
        now,
        muscles,
        equipmentIds,
        contraindications);
  }

  /** A copy for a gym: same links, a new name, remembering where it came from. */
  public Exercise cloneFor(UUID targetGym, String newName, Instant now) {
    String copyName = newName == null ? name + " (copy)" : name(newName);
    return new Exercise(
        UUID.randomUUID(),
        targetGym,
        copyName,
        category,
        movementPattern,
        mechanics,
        unilateral,
        loggingType,
        difficulty,
        instructions,
        videoUrl,
        id,
        true,
        now,
        now,
        muscles,
        equipmentIds,
        contraindications);
  }

  private static String name(String value) {
    if (value == null || value.isBlank()) {
      throw DomainException.invalidField("name", "The exercise needs a name.");
    }
    return value.strip();
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }

  private static String videoUrl(String value) {
    String url = blankToNull(value);
    if (url != null && !url.startsWith("https://") && !url.startsWith("http://")) {
      throw DomainException.invalidField(
          "video_url", "The video link starts with http:// or https://.");
    }
    return url;
  }

  private static String oneOf(String field, String value, Set<String> allowed, String fallback) {
    if (value == null && fallback != null) {
      return fallback;
    }
    if (value == null || !allowed.contains(value)) {
      throw DomainException.invalidField(
          field, "Choose one of: " + String.join(", ", allowed) + ".");
    }
    return value;
  }

  private static String optionalOneOf(String field, String value, Set<String> allowed) {
    return value == null ? null : oneOf(field, value, allowed, null);
  }

  private static List<MuscleLoad> muscles(List<MuscleLoad> given, KnownIds known) {
    List<MuscleLoad> list = given == null ? List.of() : given;
    Set<Integer> seen = new HashSet<>();
    for (MuscleLoad m : list) {
      if (m.role() == null
          || !ROLES.contains(m.role())
          || !known.muscles().contains(m.muscleId())
          || !seen.add(m.muscleId())) {
        throw DomainException.invalidField(
            "muscles", "Each muscle must exist, appear once, and be primary or secondary.");
      }
    }
    if (list.stream().noneMatch(m -> PRIMARY.equals(m.role()))) {
      throw DomainException.invalidField("muscles", "Choose at least one primary muscle.");
    }
    return List.copyOf(list);
  }

  private static List<Integer> equipment(List<Integer> given, KnownIds known) {
    List<Integer> list = given == null ? List.of() : given;
    if (!known.equipment().containsAll(list)) {
      throw DomainException.invalidField(
          "equipment_ids", "One of the equipment ids does not exist.");
    }
    return List.copyOf(new java.util.LinkedHashSet<>(list));
  }

  private static List<Contraindication> contraindications(List<Contraindication> given) {
    List<Contraindication> list = given == null ? List.of() : given;
    Set<String> seen = new HashSet<>();
    for (Contraindication c : list) {
      if (c.bodyRegion() == null
          || !REGIONS.contains(c.bodyRegion())
          || !seen.add(c.bodyRegion())) {
        throw DomainException.invalidField(
            "contraindications", "Each body region must be a known region and appear once.");
      }
    }
    return List.copyOf(list);
  }

  /** A muscle the exercise works, as primary or secondary. */
  public record MuscleLoad(int muscleId, String role) {}

  /** A body region the exercise loads, with the coach's note. */
  public record Contraindication(String bodyRegion, String note) {}
}
