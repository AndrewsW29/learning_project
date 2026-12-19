package com.gym.client.domain;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * A trainer or nutritionist looking after a client from one date, until an end date (history is
 * kept).
 */
public record StaffAssignment(
    UUID id,
    UUID gymId,
    UUID clientId,
    UUID staffMembershipId,
    String assignmentRole,
    LocalDate startsOn,
    LocalDate endsOn,
    Instant createdAt) {

  private static final Set<String> ROLES = Set.of("trainer", "nutritionist");

  /** The staff member's role in this gym must match the assignment role. */
  public static StaffAssignment start(
      UUID gymId,
      UUID clientId,
      UUID staffMembershipId,
      String assignmentRole,
      String staffMemberRole,
      LocalDate startsOn,
      LocalDate endsOn,
      LocalDate today,
      Instant now) {
    if (assignmentRole == null || !ROLES.contains(assignmentRole)) {
      throw DomainException.invalidField("assignment_role", "The role is trainer or nutritionist.");
    }
    if (!assignmentRole.equals(staffMemberRole)) {
      throw DomainException.invalidField(
          "staff_membership_id",
          "That person is not an active " + assignmentRole + " of this gym.");
    }
    LocalDate start = startsOn == null ? today : startsOn;
    requireNotBefore("ends_on", endsOn, start);
    return new StaffAssignment(
        UUID.randomUUID(), gymId, clientId, staffMembershipId, assignmentRole, start, endsOn, now);
  }

  /** Ends (or reopens, with null) the assignment. */
  public StaffAssignment endOn(LocalDate newEnd) {
    requireNotBefore("ends_on", newEnd, startsOn);
    return new StaffAssignment(
        id, gymId, clientId, staffMembershipId, assignmentRole, startsOn, newEnd, createdAt);
  }

  public boolean activeOn(LocalDate day) {
    return !startsOn.isAfter(day) && (endsOn == null || !endsOn.isBefore(day));
  }

  private static void requireNotBefore(String field, LocalDate value, LocalDate start) {
    if (value != null && value.isBefore(start)) {
      throw DomainException.invalidField(field, "The end date cannot be before the start date.");
    }
  }
}
