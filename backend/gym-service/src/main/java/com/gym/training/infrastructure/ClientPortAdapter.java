package com.gym.training.infrastructure;

import com.gym.client.application.ClearanceGate;
import com.gym.client.application.ClientAccess;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.training.application.ClientPort;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;

/** Asks the client context; training never reads client tables itself. */
@ApplicationScoped
public class ClientPortAdapter implements ClientPort {

  private final ClientAccess access;
  private final ClearanceGate gate;
  private final AuditLogger audit;

  public ClientPortAdapter(ClientAccess access, ClearanceGate gate, AuditLogger audit) {
    this.access = access;
    this.gate = gate;
    this.audit = audit;
  }

  @Override
  public boolean requireAccess(UUID clientId, UUID callerId) {
    return access.require(clientId, callerId).self();
  }

  @Override
  public boolean requireAccessAudited(UUID gymId, UUID clientId, UUID callerId, String action) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!grant.self()) {
      audit.record(
          AuditEntry.of(gymId, callerId, grant.actorRole(), action, "programs", clientId, null));
    }
    return grant.self();
  }

  @Override
  public boolean clearanceMissing(UUID clientId) {
    return gate.isBlocked(clientId);
  }
}
