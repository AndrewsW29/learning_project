package com.gym.identity.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MemberRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  /** Adds the person to the gym as invited; a person who already belongs raises a conflict. */
  Member invite(UUID gymId, String email, String fullName, String role);

  List<Member> list(UUID gymId, String role, String status, Cursor after, int limit);

  Optional<Member> find(UUID gymId, UUID membershipId);

  void save(Member member);
}
