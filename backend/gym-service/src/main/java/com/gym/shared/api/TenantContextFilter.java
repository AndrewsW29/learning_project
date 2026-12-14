package com.gym.shared.api;

import com.gym.shared.application.GymAccessPolicy;
import com.gym.shared.application.TenantContext;
import com.gym.shared.domain.DomainException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.ext.Provider;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Scopes every /gyms/{gym_id}/... request to that gym, or answers 404 when the caller is not in it.
 */
@Provider
public class TenantContextFilter implements ContainerRequestFilter {

  private final SecurityIdentity identity;
  private final TenantContext tenant;

  @Inject
  public TenantContextFilter(SecurityIdentity identity, TenantContext tenant) {
    this.identity = identity;
    this.tenant = tenant;
  }

  @Override
  public void filter(ContainerRequestContext request) {
    List<String> gymParam = request.getUriInfo().getPathParameters().get("gym_id");
    if (gymParam == null || gymParam.isEmpty() || identity.isAnonymous()) {
      return;
    }
    UUID gym = parse(gymParam.get(0));
    GymAccessPolicy.check(identity.getRoles(), gymIds(identity), gym);
    tenant.use(gym);
  }

  static UUID parse(String value) {
    try {
      return UUID.fromString(value);
    } catch (IllegalArgumentException e) {
      throw DomainException.badRequest("The gym id is not valid.");
    }
  }

  private static List<String> gymIds(SecurityIdentity identity) {
    if (!(identity.getPrincipal() instanceof JsonWebToken jwt)) {
      return List.of();
    }
    Object claim = jwt.getClaim("gym_ids");
    if (claim instanceof Collection<?> values) {
      return values.stream().map(v -> v.toString().replace("\"", "")).toList();
    }
    return List.of();
  }
}
