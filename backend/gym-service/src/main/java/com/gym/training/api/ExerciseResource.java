package com.gym.training.api;

import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import com.gym.training.application.ManageExercises;
import com.gym.training.application.SearchExercises;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.ExerciseRepository;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * The exercise library of a gym. Field names follow the Exercise schemas in
 * docs/swagger/openapi.yaml.
 */
@Path("/gyms/{gym_id}/exercises")
@Produces("application/json")
public class ExerciseResource {

  private static final String SEPARATOR = "\u0000";

  private static final Set<String> EDITABLE =
      Set.of(
          "name",
          "category",
          "movement_pattern",
          "mechanics",
          "is_unilateral",
          "logging_type",
          "difficulty",
          "instructions",
          "video_url",
          "is_active",
          "muscles",
          "equipment_ids",
          "contraindications");

  private final SearchExercises search;
  private final ManageExercises manage;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public ExerciseResource(
      SearchExercises search, ManageExercises manage, CurrentUser currentUser, JsonWebToken jwt) {
    this.search = search;
    this.manage = manage;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record MuscleIn(Integer muscleId, String role) {}

  public record ContraindicationIn(String bodyRegion, String note) {}

  public record ExerciseCreate(
      @NotNull String name,
      String category,
      String movementPattern,
      String mechanics,
      Boolean isUnilateral,
      String loggingType,
      String difficulty,
      String instructions,
      String videoUrl,
      Boolean isActive,
      List<MuscleIn> muscles,
      List<Integer> equipmentIds,
      List<ContraindicationIn> contraindications) {}

  public record ExerciseClone(String name) {}

  public record MuscleView(int muscleId, String role) {}

  public record ContraindicationView(String bodyRegion, String note) {}

  public record ExerciseView(
      UUID id,
      UUID gymId,
      String name,
      String category,
      String movementPattern,
      String mechanics,
      boolean isUnilateral,
      String loggingType,
      String difficulty,
      String instructions,
      String videoUrl,
      UUID clonedFrom,
      boolean isActive,
      Instant createdAt,
      Instant updatedAt,
      List<MuscleView> muscles,
      List<Integer> equipmentIds,
      List<ContraindicationView> contraindications) {

    static ExerciseView of(Exercise e) {
      return new ExerciseView(
          e.id(),
          e.gymId(),
          e.name(),
          e.category(),
          e.movementPattern(),
          e.mechanics(),
          e.unilateral(),
          e.loggingType(),
          e.difficulty(),
          e.instructions(),
          e.videoUrl(),
          e.clonedFrom(),
          e.active(),
          e.createdAt(),
          e.updatedAt(),
          e.muscles().stream().map(m -> new MuscleView(m.muscleId(), m.role())).toList(),
          e.equipmentIds(),
          e.contraindications().stream()
              .map(c -> new ContraindicationView(c.bodyRegion(), c.note()))
              .toList());
    }
  }

  @GET
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
  public CursorPage<ExerciseView> list(
      @PathParam("gym_id") UUID gymId,
      @QueryParam("q") String q,
      @QueryParam("category") String category,
      @QueryParam("movement_pattern") String movementPattern,
      @QueryParam("muscle") String muscle,
      @QueryParam("equipment") String equipment,
      @QueryParam("difficulty") String difficulty,
      @QueryParam("safe_for_client_id") UUID safeForClientId,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    var query =
        new SearchExercises.Query(
            q, category, movementPattern, muscle, equipment, difficulty, safeForClientId);
    List<Exercise> rows =
        search.search(
            gymId, currentUser.idFor(jwt.getSubject()), query, decode(cursor), pageSize + 1);
    boolean hasMore = rows.size() > pageSize;
    List<Exercise> page = hasMore ? rows.subList(0, pageSize) : rows;
    String next = hasMore ? encode(page.get(page.size() - 1)) : null;
    return new CursorPage<>(
        page.stream().map(ExerciseView::of).toList(), new CursorPage.Pagination(next, hasMore));
  }

  @POST
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public Response create(@PathParam("gym_id") UUID gymId, @Valid ExerciseCreate in) {
    Exercise created =
        manage.create(
            gymId,
            new Exercise.Draft(
                in.name(),
                in.category(),
                in.movementPattern(),
                in.mechanics(),
                in.isUnilateral(),
                in.loggingType(),
                in.difficulty(),
                in.instructions(),
                in.videoUrl(),
                in.isActive(),
                muscles(in.muscles()),
                in.equipmentIds(),
                contraindications(in.contraindications())));
    return Response.created(URI.create("/v1/gyms/" + gymId + "/exercises/" + created.id()))
        .entity(ExerciseView.of(created))
        .build();
  }

  @GET
  @Path("/{exercise_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
  public ExerciseView get(
      @PathParam("gym_id") UUID gymId, @PathParam("exercise_id") UUID exerciseId) {
    return ExerciseView.of(manage.get(gymId, exerciseId));
  }

  @PATCH
  @Path("/{exercise_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public ExerciseView update(
      @PathParam("gym_id") UUID gymId,
      @PathParam("exercise_id") UUID exerciseId,
      Map<String, Object> body) {
    if (body == null || body.isEmpty()) {
      throw DomainException.badRequest("Send at least one field to change.");
    }
    for (String key : body.keySet()) {
      if (!EDITABLE.contains(key)) {
        throw DomainException.badRequest("Unknown property: " + key);
      }
    }
    var edit =
        new Exercise.Edit(
            text(body, "name"),
            text(body, "category"),
            text(body, "movement_pattern"),
            text(body, "mechanics"),
            flag(body, "is_unilateral"),
            text(body, "logging_type"),
            text(body, "difficulty"),
            text(body, "instructions"),
            text(body, "video_url"),
            flag(body, "is_active"),
            muscleList(body),
            equipmentList(body),
            contraList(body));
    return ExerciseView.of(manage.update(gymId, exerciseId, edit));
  }

  @DELETE
  @Path("/{exercise_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public Response retire(
      @PathParam("gym_id") UUID gymId, @PathParam("exercise_id") UUID exerciseId) {
    manage.retire(gymId, exerciseId);
    return Response.noContent().build();
  }

  @POST
  @Path("/{exercise_id}/clone")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public Response clone(
      @PathParam("gym_id") UUID gymId,
      @PathParam("exercise_id") UUID exerciseId,
      ExerciseClone in) {
    Exercise copy = manage.cloneOf(gymId, exerciseId, in == null ? null : in.name());
    return Response.created(URI.create("/v1/gyms/" + gymId + "/exercises/" + copy.id()))
        .entity(ExerciseView.of(copy))
        .build();
  }

  private static List<Exercise.MuscleLoad> muscles(List<MuscleIn> in) {
    if (in == null) {
      return null;
    }
    return in.stream()
        .map(
            m -> {
              if (m == null || m.muscleId() == null) {
                throw DomainException.invalidField(
                    "muscles", "Each muscle needs a muscle_id and a role.");
              }
              return new Exercise.MuscleLoad(m.muscleId(), m.role());
            })
        .toList();
  }

  private static List<Exercise.Contraindication> contraindications(List<ContraindicationIn> in) {
    if (in == null) {
      return null;
    }
    return in.stream()
        .map(
            c -> {
              if (c == null) {
                throw DomainException.invalidField(
                    "contraindications", "Each entry needs a body_region.");
              }
              return new Exercise.Contraindication(c.bodyRegion(), c.note());
            })
        .toList();
  }

  private static Change<String> text(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    if (value != null && !(value instanceof String)) {
      throw DomainException.invalidField(key, "Must be text.");
    }
    return Change.set((String) value);
  }

  private static Change<Boolean> flag(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    if (!(body.get(key) instanceof Boolean value)) {
      throw DomainException.invalidField(key, "Must be true or false.");
    }
    return Change.set(value);
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> objects(Map<String, Object> body, String key) {
    if (!(body.get(key) instanceof List<?> list)
        || list.stream().anyMatch(i -> !(i instanceof Map))) {
      throw DomainException.invalidField(key, "Must be a list.");
    }
    return (List<Map<String, Object>>) list;
  }

  private static Change<List<Exercise.MuscleLoad>> muscleList(Map<String, Object> body) {
    if (!body.containsKey("muscles")) {
      return Change.keep();
    }
    return Change.set(
        objects(body, "muscles").stream()
            .map(
                m -> {
                  if (!(m.get("muscle_id") instanceof Number id)
                      || !(m.get("role") instanceof String role)) {
                    throw DomainException.invalidField(
                        "muscles", "Each muscle needs a muscle_id and a role.");
                  }
                  return new Exercise.MuscleLoad(id.intValue(), role);
                })
            .toList());
  }

  private static Change<List<Integer>> equipmentList(Map<String, Object> body) {
    if (!body.containsKey("equipment_ids")) {
      return Change.keep();
    }
    if (!(body.get("equipment_ids") instanceof List<?> list)
        || list.stream().anyMatch(i -> !(i instanceof Number))) {
      throw DomainException.invalidField("equipment_ids", "Must be a list of ids.");
    }
    return Change.set(list.stream().map(i -> ((Number) i).intValue()).toList());
  }

  private static Change<List<Exercise.Contraindication>> contraList(Map<String, Object> body) {
    if (!body.containsKey("contraindications")) {
      return Change.keep();
    }
    return Change.set(
        objects(body, "contraindications").stream()
            .map(
                c -> {
                  if (!(c.get("body_region") instanceof String region)) {
                    throw DomainException.invalidField(
                        "contraindications", "Each entry needs a body_region.");
                  }
                  return new Exercise.Contraindication(
                      region, c.get("note") instanceof String n ? n : null);
                })
            .toList());
  }

  private static String encode(Exercise last) {
    String raw = last.name().toLowerCase(Locale.ROOT) + SEPARATOR + last.id();
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
  }

  private static ExerciseRepository.Cursor decode(String value) {
    if (value == null) {
      return null;
    }
    try {
      String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
      int at = raw.lastIndexOf(SEPARATOR);
      return new ExerciseRepository.Cursor(
          raw.substring(0, at), UUID.fromString(raw.substring(at + 1)));
    } catch (RuntimeException e) {
      throw DomainException.badRequest("The cursor is not valid.");
    }
  }
}
