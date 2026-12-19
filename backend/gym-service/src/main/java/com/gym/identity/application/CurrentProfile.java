package com.gym.identity.application;

import com.gym.identity.domain.Membership;
import com.gym.identity.domain.User;
import com.gym.identity.domain.UserRepository;
import com.gym.shared.application.CurrentUser;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Who am I: my user, my gyms and whether I am a platform admin. */
@ApplicationScoped
public class CurrentProfile {

  /** The caller with every gym they belong to. */
  public record Profile(
      User user, boolean platformAdmin, List<Membership> memberships, Map<UUID, UUID> clientIds) {}

  private final UserRepository users;

  public CurrentProfile(UserRepository users) {
    this.users = users;
  }

  public Profile of(String subject) {
    User user = users.findBySubject(subject).orElseThrow(CurrentUser::unknown);
    return new Profile(
        user,
        users.isPlatformAdmin(user.id()),
        users.membershipsOf(user.id()),
        users.clientProfilesOf(user.id()));
  }
}
