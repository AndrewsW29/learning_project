package com.gym.client.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StaffAssignmentRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  /** The role of an active membership of this gym, or empty when it is not one. */
  Optional<String> activeRoleOf(UUID gymId, UUID staffMembershipId);

  /** Whether the staff member already has an open assignment for the client in this role. */
  boolean hasOpenAssignment(UUID clientId, UUID staffMembershipId, String role);

  void add(StaffAssignment assignment);

  Optional<StaffAssignment> find(UUID clientId, UUID assignmentId);

  void save(StaffAssignment assignment);

  /** Every assignment of the client, history included, newest first. */
  List<StaffAssignment> list(UUID clientId, Cursor after, int limit);
}
