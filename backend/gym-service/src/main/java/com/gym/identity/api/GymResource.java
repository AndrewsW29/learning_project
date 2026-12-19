package com.gym.identity.api;

import com.gym.identity.application.GymService;
import com.gym.identity.domain.Gym;
import com.gym.identity.domain.GymRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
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
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Gyms (tenants). Field names follow the Gym schemas in docs/swagger/openapi.yaml. */
@Path("/gyms")
@Produces("application/json")
public class GymResource {

  private static final String SLUG = "^[a-z0-9]+(-[a-z0-9]+)*$";

  private final GymService gyms;

  public GymResource(GymService gyms) {
    this.gyms = gyms;
  }

  public record GymCreate(
      @NotBlank String name,
      @NotBlank @Pattern(regexp = SLUG, message = "must be lowercase letters, digits and dashes")
          String slug,
      String timezone,
      @Pattern(regexp = "^[A-Z]{2}$", message = "must be a two-letter code") String countryCode,
      String defaultUnits,
      Map<String, Object> settings,
      @NotBlank @Email String firstAdminEmail) {}

  public record GymUpdate(
      String name,
      String timezone,
      @Pattern(regexp = "^[A-Z]{2}$", message = "must be a two-letter code") String countryCode,
      String defaultUnits,
      Map<String, Object> settings) {}

  public record GymView(
      UUID id,
      String name,
      String slug,
      String timezone,
      String countryCode,
      String defaultUnits,
      Map<String, Object> settings,
      Instant createdAt,
      Instant updatedAt,
      Instant deletedAt) {

    static GymView of(Gym g) {
      return new GymView(
          g.id(),
          g.name(),
          g.slug(),
          g.timezone(),
          g.countryCode(),
          g.defaultUnits(),
          g.settings(),
          g.createdAt(),
          g.updatedAt(),
          null);
    }
  }

  @GET
  @RolesAllowed(Roles.PLATFORM_ADMIN)
  public CursorPage<GymView> list(
      @QueryParam("q") String q,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    GymRepository.Cursor after =
        decoded == null ? null : new GymRepository.Cursor(decoded.createdAt(), decoded.id());
    CursorPage<Gym> page =
        CursorPage.of(
            gyms.list(q, after, pageSize + 1),
            pageSize,
            g -> new CursorPage.Cursor(g.createdAt(), g.id()));
    return new CursorPage<>(page.data().stream().map(GymView::of).toList(), page.pagination());
  }

  @POST
  @RolesAllowed(Roles.PLATFORM_ADMIN)
  public Response create(@Valid GymCreate input) {
    Gym gym =
        gyms.open(
            new GymService.NewGym(
                input.name(),
                input.slug(),
                input.timezone(),
                input.countryCode(),
                input.defaultUnits(),
                input.settings(),
                input.firstAdminEmail()));
    return Response.created(URI.create("/v1/gyms/" + gym.id())).entity(GymView.of(gym)).build();
  }

  @GET
  @Path("/{gym_id}")
  @RolesAllowed({
    Roles.PLATFORM_ADMIN,
    Roles.GYM_ADMIN,
    Roles.TRAINER,
    Roles.NUTRITIONIST,
    Roles.CLIENT
  })
  public GymView get(@PathParam("gym_id") UUID gymId) {
    return GymView.of(gyms.get(gymId));
  }

  @PATCH
  @Path("/{gym_id}")
  @RolesAllowed({Roles.PLATFORM_ADMIN, Roles.GYM_ADMIN})
  public GymView update(@PathParam("gym_id") UUID gymId, @Valid GymUpdate input) {
    return GymView.of(
        gyms.update(
            gymId,
            new GymService.GymChange(
                input.name(),
                input.timezone(),
                input.countryCode(),
                input.defaultUnits(),
                input.settings())));
  }

  @DELETE
  @Path("/{gym_id}")
  @RolesAllowed(Roles.PLATFORM_ADMIN)
  public Response delete(@PathParam("gym_id") UUID gymId) {
    gyms.close(gymId);
    return Response.noContent().build();
  }
}
