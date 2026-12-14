package com.gym.compliance.api;

import com.gym.compliance.domain.DeviceTokenRepository;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.Roles;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Response;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Registers a phone for alerts. A phone belongs to a person, not to one gym, so there is no gym in
 * the path.
 */
@Path("/device-tokens/{token_id}")
@Produces("application/json")
@RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
public class DeviceTokenResource {

  private final DeviceTokenRepository devices;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public DeviceTokenResource(
      DeviceTokenRepository devices, CurrentUser currentUser, JsonWebToken jwt) {
    this.devices = devices;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  public record DeviceTokenInput(
      @NotBlank @Pattern(regexp = "ios|android", message = "must be ios or android")
          String platform,
      @NotBlank String token) {}

  public record DeviceTokenView(UUID id, String platform) {}

  @PUT
  public Response register(@PathParam("token_id") UUID tokenId, @Valid DeviceTokenInput input) {
    boolean created =
        devices.register(
            currentUser.idFor(jwt.getSubject()), tokenId, input.platform(), input.token());
    return Response.status(created ? Response.Status.CREATED : Response.Status.OK)
        .entity(new DeviceTokenView(tokenId, input.platform()))
        .build();
  }
}
