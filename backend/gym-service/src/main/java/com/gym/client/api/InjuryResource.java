package com.gym.client.api;

import com.gym.client.application.InjuryService;
import com.gym.client.domain.Injury;
import com.gym.client.domain.InjuryRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/** A client's injuries. Field names follow the Injury schemas in docs/swagger/openapi.yaml. */
@Path("/gyms/{gym_id}/clients/{client_id}/injuries")
@Produces("application/json")
@RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
public class InjuryResource {

  private final InjuryService injuries;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public InjuryResource(InjuryService injuries, CurrentUser currentUser, JsonWebToken jwt) {
    this.injuries = injuries;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record InjuryCreate(
      @NotBlank String bodyRegion, String side, String status, String notes, LocalDate startedOn) {}

  public record InjuryUpdate(String side, String status, String notes, LocalDate startedOn) {}

  public record InjuryView(
      UUID id,
      UUID gymId,
      UUID clientId,
      String bodyRegion,
      String side,
      String status,
      String notes,
      LocalDate startedOn,
      LocalDate resolvedOn,
      Instant createdAt,
      Instant updatedAt) {

    static InjuryView of(Injury i) {
      return new InjuryView(
          i.id(),
          i.gymId(),
          i.clientId(),
          i.region().code(),
          i.side(),
          i.status().code(),
          i.notes(),
          i.startedOn(),
          i.resolvedOn(),
          i.createdAt(),
          i.updatedAt());
    }
  }

  @GET
  public CursorPage<InjuryView> list(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    InjuryRepository.Cursor after =
        decoded == null ? null : new InjuryRepository.Cursor(decoded.createdAt(), decoded.id());
    var rows =
        injuries.list(gymId, clientId, currentUser.idFor(jwt.getSubject()), after, pageSize + 1);
    CursorPage<Injury> page =
        CursorPage.of(rows, pageSize, i -> new CursorPage.Cursor(i.createdAt(), i.id()));
    return new CursorPage<>(page.data().stream().map(InjuryView::of).toList(), page.pagination());
  }

  @POST
  public Response create(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @Valid InjuryCreate input) {
    Injury injury =
        injuries.record(
            gymId,
            clientId,
            currentUser.idFor(jwt.getSubject()),
            new InjuryService.NewInjury(
                input.bodyRegion(),
                input.side(),
                input.status(),
                input.notes(),
                input.startedOn()));
    return Response.status(Response.Status.CREATED).entity(InjuryView.of(injury)).build();
  }

  @PATCH
  @Path("/{injury_id}")
  public InjuryView update(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @PathParam("injury_id") UUID injuryId,
      InjuryUpdate input) {
    var change =
        new InjuryService.InjuryChange(
            input.side(), input.status(), input.notes(), input.startedOn());
    return InjuryView.of(
        injuries.update(gymId, clientId, injuryId, currentUser.idFor(jwt.getSubject()), change));
  }
}
