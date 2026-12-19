package com.gym.client.application;

import com.gym.client.domain.StaffAssignment;
import com.gym.client.domain.StaffAssignmentRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.DomainException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Who looks after a client. Only gym admins change it (checked at the API); anyone with access
 * reads it.
 */
@ApplicationScoped
public class StaffAssignmentService {

  private static final String ENTITY = "client_staff_assignments";

  private final ClientAccess access;
  private final StaffAssignmentRepository assignments;
  private final AuditLogger audit;
  private final Clock clock;

  @Inject
  public StaffAssignmentService(
      ClientAccess access, StaffAssignmentRepository assignments, AuditLogger audit) {
    this(access, assignments, audit, Clock.systemUTC());
  }

  StaffAssignmentService(
      ClientAccess access, StaffAssignmentRepository assignments, AuditLogger audit, Clock clock) {
    this.access = access;
    this.assignments = assignments;
    this.audit = audit;
    this.clock = clock;
  }

  public StaffAssignment assign(
      UUID gymId,
      UUID clientId,
      UUID callerId,
      UUID staffMembershipId,
      String role,
      LocalDate startsOn,
      LocalDate endsOn) {
    access.require(clientId, callerId);
    if (staffMembershipId == null) {
      throw DomainException.invalidField("staff_membership_id", "Choose a staff member.");
    }
    String memberRole = assignments.activeRoleOf(gymId, staffMembershipId).orElse(null);
    StaffAssignment assignment =
        StaffAssignment.start(
            gymId,
            clientId,
            staffMembershipId,
            role,
            memberRole,
            startsOn,
            endsOn,
            today(),
            clock.instant());
    if (assignments.hasOpenAssignment(clientId, staffMembershipId, role)) {
      throw DomainException.invalidField(
          "staff_membership_id", "That person already looks after this client.");
    }
    assignments.add(assignment);
    return assignment;
  }

  public List<StaffAssignment> list(
      UUID gymId, UUID clientId, UUID callerId, StaffAssignmentRepository.Cursor after, int limit) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!grant.self()) {
      audit.record(
          AuditEntry.of(
              gymId, callerId, grant.actorRole(), "client.staff.read", ENTITY, clientId, null));
    }
    return assignments.list(clientId, after, limit);
  }

  public StaffAssignment endOn(
      UUID gymId, UUID clientId, UUID assignmentId, UUID callerId, LocalDate endsOn) {
    access.require(clientId, callerId);
    StaffAssignment updated =
        assignments
            .find(clientId, assignmentId)
            .orElseThrow(() -> DomainException.notFound("Resource not found."))
            .endOn(endsOn);
    assignments.save(updated);
    return updated;
  }

  private LocalDate today() {
    Instant now = clock.instant();
    return now.atZone(ZoneOffset.UTC).toLocalDate();
  }
}
