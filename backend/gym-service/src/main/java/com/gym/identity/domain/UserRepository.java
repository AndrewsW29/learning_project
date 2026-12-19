package com.gym.identity.domain;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

  Optional<User> findBySubject(String subject);

  /** Every gym the person still belongs to (ended memberships and closed gyms are left out). */
  List<Membership> membershipsOf(UUID userId);

  boolean isPlatformAdmin(UUID userId);

  /** Client profile id per client membership id, for the memberships that have a profile. */
  Map<UUID, UUID> clientProfilesOf(UUID userId);

  /** Stores the profile fields and returns the saved row. */
  User save(User user);
}
