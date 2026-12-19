package com.gym.client.api;

import com.gym.client.application.RecordClearance;
import com.gym.client.application.ScreeningService;
import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * A client's health screenings. Field names follow the HealthScreening schemas in
 * docs/swagger/openapi.yaml.
 */
@Path("/gyms/{gym_id}/clients/{client_id}/screenings")
@Produces("application/json")
@RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
public class ScreeningResource {

  private final ScreeningService screenings;
  private final RecordClearance clearance;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public ScreeningResource(
      ScreeningService screenings,
      RecordClearance clearance,
      CurrentUser currentUser,
      JsonWebToken jwt) {
    this.screenings = screenings;
    this.clearance = clearance;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record ScreeningCreate(
      String screeningType,
      @NotNull Map<String, Object> answers,
      @NotNull Instant signedAt,
      @NotBlank String signedName) {}

  public record ClearanceInput(@NotBlank String clearanceNote, Instant clearanceRecordedAt) {}

  public record ScreeningView(
      UUID id,
      UUID gymId,
      UUID clientId,
      String screeningType,
      Map<String, Boolean> answers,
      boolean anyYes,
      boolean clearanceRequired,
      Instant clearanceRecordedAt,
      String clearanceNote,
      Instant signedAt,
      String signedName,
      Instant createdAt) {

    static ScreeningView of(Screening s) {
      return new ScreeningView(
          s.id(),
          s.gymId(),
          s.clientId(),
          s.screeningType(),
          s.answers(),
          s.anyYes(),
          s.clearanceRequired(),
          s.clearanceRecordedAt(),
          s.clearanceNote(),
          s.signedAt(),
          s.signedName(),
          s.createdAt());
    }
  }

  @GET
  public CursorPage<ScreeningView> list(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    ScreeningRepository.Cursor after =
        decoded == null ? null : new ScreeningRepository.Cursor(decoded.createdAt(), decoded.id());
    var rows = screenings.list(gymId, clientId, caller(), after, pageSize + 1);
    CursorPage<Screening> page =
        CursorPage.of(rows, pageSize, s -> new CursorPage.Cursor(s.createdAt(), s.id()));
    return new CursorPage<>(
        page.data().stream().map(ScreeningView::of).toList(), page.pagination());
  }

  @POST
  public Response create(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @Valid ScreeningCreate in) {
    Screening created =
        screenings.submit(
            gymId,
            clientId,
            caller(),
            in.screeningType(),
            in.answers(),
            in.signedAt(),
            in.signedName());
    return Response.created(
            URI.create(
                "/v1/gyms/" + gymId + "/clients/" + clientId + "/screenings/" + created.id()))
        .entity(ScreeningView.of(created))
        .build();
  }

  @GET
  @Path("/{screening_id}")
  public ScreeningView get(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @PathParam("screening_id") UUID screeningId) {
    return ScreeningView.of(screenings.get(gymId, clientId, screeningId, caller()));
  }

  @POST
  @Path("/{screening_id}/clearance")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER})
  public ScreeningView recordClearance(
      @PathParam("gym_id") UUID gymId,
      @PathParam("client_id") UUID clientId,
      @PathParam("screening_id") UUID screeningId,
      @Valid ClearanceInput in) {
    return ScreeningView.of(
        clearance.record(
            gymId, clientId, screeningId, caller(), in.clearanceNote(), in.clearanceRecordedAt()));
  }

  private UUID caller() {
    return currentUser.idFor(jwt.getSubject());
  }
}
