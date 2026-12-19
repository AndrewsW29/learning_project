package com.gym.training.api;

import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import com.gym.training.application.ProgramService;
import com.gym.training.domain.Program;
import com.gym.training.domain.ProgramRepository;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/** Programs of a gym. Field names follow the Program schemas in docs/swagger/openapi.yaml. */
@Path("/gyms/{gym_id}/programs")
@Produces("application/json")
public class ProgramResource {

  private static final Set<String> EDITABLE =
      Set.of("name", "goal_type", "training_style_id", "weeks", "status", "start_date");

  private final ProgramService programs;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public ProgramResource(ProgramService programs, CurrentUser currentUser, JsonWebToken jwt) {
    this.programs = programs;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record LineIn(
      UUID exerciseId,
      Integer position,
      Integer sets,
      Integer repMin,
      Integer repMax,
      Double targetRir,
      Integer restSec,
      String tempo,
      Integer supersetGroup,
      Map<String, Object> progressionRule,
      String notes) {}

  public record DayIn(Integer weekNo, Integer dayNo, String label, List<LineIn> exercises) {}

  public record ProgramCreate(
      @NotNull String name,
      UUID clientId,
      String goalType,
      UUID trainingStyleId,
      Integer weeks,
      Boolean isTemplate,
      String status,
      LocalDate startDate,
      List<DayIn> days) {}

  public record ProgramClone(UUID clientId, String name) {}

  public record DaysPut(@NotNull List<DayIn> days) {}

  public record LineView(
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

  public record DayView(UUID id, int weekNo, int dayNo, String label, List<LineView> exercises) {}

  public record VolumeView(
      int weekNo, int muscleId, String muscleCode, String muscleName, double sets, String status) {}

  public record ProgramView(
      UUID id,
      UUID gymId,
      UUID clientId,
      String name,
      String goalType,
      UUID trainingStyleId,
      Integer weeks,
      boolean isTemplate,
      UUID clonedFrom,
      String status,
      LocalDate startDate,
      UUID createdBy,
      Instant createdAt,
      Instant updatedAt,
      List<DayView> days,
      List<VolumeView> weeklyVolume) {

    static ProgramView of(Program p, List<ProgramService.VolumeRow> volume) {
      return new ProgramView(
          p.id(),
          p.gymId(),
          p.clientId(),
          p.name(),
          p.goalType(),
          p.trainingStyleId(),
          p.weeks(),
          p.template(),
          p.clonedFrom(),
          p.status(),
          p.startDate(),
          p.createdBy(),
          p.createdAt(),
          p.updatedAt(),
          p.days().stream()
              .map(
                  d ->
                      new DayView(
                          d.id(),
                          d.weekNo(),
                          d.dayNo(),
                          d.label(),
                          d.lines().stream().map(ProgramView::line).toList()))
              .toList(),
          volume.stream()
              .map(
                  v ->
                      new VolumeView(
                          v.weekNo(), v.muscleId(), v.code(), v.name(), v.sets(), v.status()))
              .toList());
    }

    private static LineView line(Program.Line l) {
      return new LineView(
          l.id(),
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
          l.notes());
    }

    static ProgramView of(ProgramService.Detailed d) {
      return of(d.program(), d.weeklyVolume());
    }
  }

  @GET
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.CLIENT})
  public CursorPage<ProgramView> list(
      @PathParam("gym_id") UUID gymId,
      @QueryParam("client_id") UUID clientId,
      @QueryParam("is_template") Boolean isTemplate,
      @QueryParam("status") String status,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    ProgramRepository.Cursor after =
        decoded == null ? null : new ProgramRepository.Cursor(decoded.createdAt(), decoded.id());
    var rows =
        programs.list(
            gymId,
            caller(),
            new ProgramRepository.Filter(clientId, isTemplate, status),
            after,
            pageSize + 1);
    CursorPage<Program> page =
        CursorPage.of(rows, pageSize, p -> new CursorPage.Cursor(p.createdAt(), p.id()));
    return new CursorPage<>(
        page.data().stream().map(p -> ProgramView.of(p, List.of())).toList(), page.pagination());
  }

  @POST
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public Response create(@PathParam("gym_id") UUID gymId, @Valid ProgramCreate in) {
    var draft =
        new Program.Draft(
            in.name(),
            in.clientId(),
            in.isTemplate(),
            in.goalType(),
            in.trainingStyleId(),
            in.weeks(),
            in.status(),
            in.startDate());
    var created = programs.create(gymId, caller(), draft, days(in.days()));
    return Response.created(URI.create("/v1/gyms/" + gymId + "/programs/" + created.program().id()))
        .entity(ProgramView.of(created))
        .build();
  }

  @GET
  @Path("/{program_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.CLIENT})
  public ProgramView get(@PathParam("gym_id") UUID gymId, @PathParam("program_id") UUID programId) {
    return ProgramView.of(programs.get(gymId, programId, caller()));
  }

  @PATCH
  @Path("/{program_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public ProgramView update(
      @PathParam("gym_id") UUID gymId,
      @PathParam("program_id") UUID programId,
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
        new Program.Edit(
            text(body, "name"),
            text(body, "goal_type"),
            uuid(body, "training_style_id"),
            whole(body, "weeks"),
            text(body, "status"),
            date(body, "start_date"));
    return ProgramView.of(programs.update(gymId, programId, caller(), edit));
  }

  @PUT
  @Path("/{program_id}/days")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public ProgramView replaceDays(
      @PathParam("gym_id") UUID gymId, @PathParam("program_id") UUID programId, @Valid DaysPut in) {
    return ProgramView.of(programs.replaceDays(gymId, programId, caller(), days(in.days())));
  }

  @POST
  @Path("/{program_id}/clone")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public Response clone(
      @PathParam("gym_id") UUID gymId, @PathParam("program_id") UUID programId, ProgramClone in) {
    var copy =
        programs.cloneProgram(
            gymId,
            programId,
            caller(),
            in == null ? null : in.clientId(),
            in == null ? null : in.name());
    return Response.created(URI.create("/v1/gyms/" + gymId + "/programs/" + copy.program().id()))
        .entity(ProgramView.of(copy))
        .build();
  }

  private UUID caller() {
    return currentUser.idFor(jwt.getSubject());
  }

  private static List<Program.Day> days(List<DayIn> in) {
    if (in == null) {
      return List.of();
    }
    return in.stream().map(ProgramResource::day).toList();
  }

  private static Program.Day day(DayIn d) {
    if (d == null || d.dayNo() == null || d.label() == null) {
      throw DomainException.invalidField("days", "Each day needs a day_no and a label.");
    }
    List<LineIn> lines = d.exercises() == null ? List.of() : d.exercises();
    return new Program.Day(
        UUID.randomUUID(),
        d.weekNo() == null ? 1 : d.weekNo(),
        d.dayNo(),
        d.label(),
        lines.stream().map(ProgramResource::line).toList());
  }

  private static Program.Line line(LineIn l) {
    if (l == null || l.exerciseId() == null || l.position() == null || l.sets() == null) {
      throw DomainException.invalidField(
          "days", "Each exercise needs an exercise_id, a position and sets.");
    }
    return new Program.Line(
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
        l.notes());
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

  private static Change<Integer> whole(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    if (value == null) {
      return Change.set(null);
    }
    if (!(value instanceof Number n) || n.doubleValue() != n.intValue()) {
      throw DomainException.invalidField(key, "Must be a whole number.");
    }
    return Change.set(n.intValue());
  }

  private static Change<UUID> uuid(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    try {
      return Change.set(value == null ? null : UUID.fromString(String.valueOf(value)));
    } catch (IllegalArgumentException e) {
      throw DomainException.invalidField(key, "Must be an id.");
    }
  }

  private static Change<LocalDate> date(Map<String, Object> body, String key) {
    if (!body.containsKey(key)) {
      return Change.keep();
    }
    Object value = body.get(key);
    try {
      return Change.set(value == null ? null : LocalDate.parse(String.valueOf(value)));
    } catch (DateTimeParseException e) {
      throw DomainException.invalidField(key, "Use a date like 2026-12-19.");
    }
  }
}
