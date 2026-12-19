package com.gym.identity.api;

import com.gym.identity.application.CurrentProfile;
import com.gym.identity.application.UpdateProfile;
import com.gym.identity.domain.Membership;
import com.gym.identity.domain.User;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * The signed-in person. Field names follow CurrentUser and UserUpdate in docs/swagger/openapi.yaml.
 */
@Path("/me")
@Produces("application/json")
@RolesAllowed({"platform_admin", "gym_admin", "trainer", "nutritionist", "client"})
public class MeResource {

  private static final Set<String> EDITABLE =
      Set.of("full_name", "preferred_name", "phone", "locale", "display_units");

  private final CurrentProfile profile;
  private final UpdateProfile updateProfile;
  private final JsonWebToken jwt;

  public MeResource(CurrentProfile profile, UpdateProfile updateProfile, JsonWebToken jwt) {
    this.profile = profile;
    this.updateProfile = updateProfile;
    this.jwt = jwt;
  }

  public record UserView(
      UUID id,
      String email,
      String fullName,
      String preferredName,
      String phone,
      String locale,
      String displayUnits,
      Instant createdAt,
      Instant updatedAt,
      Instant deletedAt) {

    static UserView of(User u) {
      return new UserView(
          u.id(),
          u.email(),
          u.fullName(),
          u.preferredName(),
          u.phone(),
          u.locale(),
          u.displayUnits(),
          u.createdAt(),
          u.updatedAt(),
          null);
    }
  }

  /** The person inside a membership: just enough to show who they are. */
  public record MemberPerson(
      UUID id, String email, String fullName, String preferredName, String phone) {}

  public record MembershipView(
      UUID id,
      UUID gymId,
      UUID clientId,
      UUID userId,
      String role,
      String status,
      Instant joinedAt,
      Instant endedAt,
      Instant createdAt,
      Instant updatedAt,
      MemberPerson user) {

    static MembershipView of(Membership m, User u, UUID clientId) {
      return new MembershipView(
          m.id(),
          m.gymId(),
          clientId,
          m.userId(),
          m.role(),
          m.status(),
          m.joinedAt(),
          m.endedAt(),
          m.createdAt(),
          m.updatedAt(),
          new MemberPerson(u.id(), u.email(), u.fullName(), u.preferredName(), u.phone()));
    }
  }

  public record CurrentUserView(
      UserView user, boolean isPlatformAdmin, List<MembershipView> memberships) {}

  @GET
  public CurrentUserView get() {
    CurrentProfile.Profile me = profile.of(jwt.getSubject());
    return new CurrentUserView(
        UserView.of(me.user()),
        me.platformAdmin(),
        me.memberships().stream()
            .map(m -> MembershipView.of(m, me.user(), me.clientIds().get(m.id())))
            .toList());
  }

  @PATCH
  public UserView update(Map<String, Object> body) {
    if (body == null || body.isEmpty()) {
      throw DomainException.badRequest("Send at least one field to change.");
    }
    for (String key : body.keySet()) {
      if (!EDITABLE.contains(key)) {
        throw DomainException.badRequest("Unknown property: " + key);
      }
    }
    User.ProfileChange change =
        new User.ProfileChange(
            text(body, "full_name"),
            text(body, "preferred_name"),
            text(body, "phone"),
            text(body, "locale"),
            text(body, "display_units"));
    return UserView.of(updateProfile.apply(jwt.getSubject(), change));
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
}
