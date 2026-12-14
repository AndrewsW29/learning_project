package com.gym.compliance.domain;

import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import java.util.Map;
import java.util.UUID;

/** One line of the append-only audit log: who did what to which record, and why. */
public record AuditEntry(
    UUID gymId,
    UUID actorUserId,
    String actorRole,
    String action,
    String entityTable,
    UUID clientId,
    String reason,
    Map<String, String> metadata) {

  public static AuditEntry of(
      UUID gymId,
      UUID actorUserId,
      String actorRole,
      String action,
      String entityTable,
      UUID clientId,
      String reason) {
    if (action == null || action.isBlank()) {
      throw DomainException.unprocessable("An audit entry needs an action.");
    }
    boolean platformAccess = Roles.PLATFORM_ADMIN.equals(actorRole);
    if (platformAccess && (reason == null || reason.isBlank())) {
      throw DomainException.unprocessable("Platform support access needs a reason.");
    }
    return new AuditEntry(
        gymId, actorUserId, actorRole, action, entityTable, clientId, reason, Map.of());
  }

  public AuditEntry with(Map<String, String> details) {
    return new AuditEntry(
        gymId, actorUserId, actorRole, action, entityTable, clientId, reason, Map.copyOf(details));
  }
}
