package com.gym.shared.application;

import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import java.util.Collection;
import java.util.UUID;

/** Decides whether a caller may touch a gym. Other gyms look like they do not exist. */
public final class GymAccessPolicy {

  private GymAccessPolicy() {}

  public static void check(Collection<String> roles, Collection<String> gymIds, UUID requestedGym) {
    if (roles.contains(Roles.PLATFORM_ADMIN)) {
      return;
    }
    if (gymIds.contains(requestedGym.toString())) {
      return;
    }
    throw DomainException.notFound("Resource not found.");
  }
}
