package com.gym.client.application;

import com.gym.client.domain.InjuryRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;
import java.util.UUID;

/** Which body regions a client cannot load right now, for screens that hide or flag exercises. */
@ApplicationScoped
public class InjuryRegions {

  private static final String ENTITY = "client_injuries";

  private final ClientAccess access;
  private final InjuryRepository injuries;
  private final AuditLogger audit;

  public InjuryRegions(ClientAccess access, InjuryRepository injuries, AuditLogger audit) {
    this.access = access;
    this.injuries = injuries;
    this.audit = audit;
  }

  /**
   * Regions of injuries that are not resolved. A staff caller's use of the client's health data is
   * audited.
   */
  public Set<String> activeFor(UUID gymId, UUID clientId, UUID callerId) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!grant.self()) {
      audit.record(
          AuditEntry.of(
              gymId, callerId, grant.actorRole(), "client.injuries.read", ENTITY, clientId, null));
    }
    return injuries.activeRegions(clientId);
  }
}
