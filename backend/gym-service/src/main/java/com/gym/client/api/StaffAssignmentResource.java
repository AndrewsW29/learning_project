package com.gym.client.api;

import com.gym.client.application.StaffAssignmentService;
import com.gym.client.domain.StaffAssignment;
import com.gym.client.domain.StaffAssignmentRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Who looks after a client. Field names follow the StaffAssignment schemas in
 * docs/swagger/openapi.yaml.
 */
@Path("/gyms/{gym_id}/clients/{client_id}/staff")
@Produces("application/json")
public class StaffAssignmentResource {

  private final StaffAssignmentService assignments;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public StaffAssignmentResource(
      StaffAssignmentService assignments, CurrentUser currentUser, JsonWebToken jwt) {
    this.assignments = assignments;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record StaffAssignmentCreate(
      @NotNull UUID staffMembershipId,
      @NotBlank String assignmentRole,
      LocalDate startsOn,
      LocalDate endsOn) {}

  public record StaffAssignmentView(
      UUID id,
      UUID gymId,
      UUID clientId,
      UUID staffMembershipId,
      String assignmentRole,
      LocalDate startsOn,
      LocalDate endsOn,
      Instant createdAt) {

    static StaffAssignmentView of(StaffAssignment a) {
      return new StaffAssignmentView(
          a.id(),
          a.gymId(),
          a.clientId(),
          a.staffMembershipId(),
          a.assignmentRole(),
          a.startsOn(),
          a.endsOn(),
          a.createdAt());
    }
  }

  @GET
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
  public CursorPage<StaffAssignmentView> list(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    StaffAssignmentRepository.Cursor after =
        decoded == null
            ? null
            : new StaffAssignmentRepository.Cursor(decoded.createdAt(), decoded.id());
    var rows = assignments.list(gymId, clientId, caller(), after, pageSize + 1);
    CursorPage<StaffAssignment> page =
        CursorPage.of(rows, pageSize, a -> new CursorPage.Cursor(a.createdAt(), a.id()));
    return new CursorPage<>(
        page.data().stream().map(StaffAssignmentView::of).toList(), page.pagination());
  }

  @POST
  @RolesAllowed(Roles.GYM_ADMIN)
  public Response assign(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @Valid StaffAssignmentCreate in) {
    StaffAssignment created =
        assignments.assign(
            gymId,
            clientId,
            caller(),
            in.staffMembershipId(),
            in.assignmentRole(),
            in.startsOn(),
            in.endsOn());
    return Response.created(
            URI.create("/v1/gyms/" + gymId + "/clients/" + clientId + "/staff/" + created.id()))
        .entity(StaffAssignmentView.of(created))
        .build();
  }

  @PATCH
  @Path("/{assignment_id}")
  @RolesAllowed(Roles.GYM_ADMIN)
  public StaffAssignmentView end(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @PathParam("assignment_id") UUID assignmentId,
      Map<String, Object> body) {
    if (body == null || body.isEmpty()) {
      throw DomainException.badRequest("Send ends_on.");
    }
    if (body.size() > 1 || !body.containsKey("ends_on")) {
      throw DomainException.badRequest("Only ends_on can change.");
    }
    return StaffAssignmentView.of(
        assignments.endOn(gymId, clientId, assignmentId, caller(), date(body.get("ends_on"))));
  }

  private UUID caller() {
    return currentUser.idFor(jwt.getSubject());
  }

  private static LocalDate date(Object value) {
    if (value == null) {
      return null;
    }
    try {
      return LocalDate.parse(String.valueOf(value));
    } catch (DateTimeParseException e) {
      throw DomainException.invalidField("ends_on", "Use a date like 2026-06-01.");
    }
  }
}
