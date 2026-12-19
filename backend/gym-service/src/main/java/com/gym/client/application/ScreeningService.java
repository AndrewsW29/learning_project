package com.gym.client.application;

import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.DomainException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Submitting and reading health screenings. A client reaches only their own; staff only their
 * clients'.
 */
@ApplicationScoped
public class ScreeningService {

  private static final String ENTITY = "health_screenings";

  private final ClientAccess access;
  private final ScreeningRepository screenings;
  private final AuditLogger audit;
  private final Clock clock;

  @Inject
  public ScreeningService(ClientAccess access, ScreeningRepository screenings, AuditLogger audit) {
    this(access, screenings, audit, Clock.systemUTC());
  }

  ScreeningService(
      ClientAccess access, ScreeningRepository screenings, AuditLogger audit, Clock clock) {
    this.access = access;
    this.screenings = screenings;
    this.audit = audit;
    this.clock = clock;
  }

  public Screening submit(
      UUID gymId,
      UUID clientId,
      UUID callerId,
      String type,
      Map<String, Object> answers,
      Instant signedAt,
      String signedName) {
    access.require(clientId, callerId);
    Screening screening =
        Screening.submit(gymId, clientId, type, answers, signedAt, signedName, clock.instant());
    screenings.add(screening);
    return screening;
  }

  public List<Screening> list(
      UUID gymId, UUID clientId, UUID callerId, ScreeningRepository.Cursor after, int limit) {
    auditStaffRead(gymId, clientId, callerId, "client.screenings.read");
    return screenings.list(clientId, after, limit);
  }

  public Screening get(UUID gymId, UUID clientId, UUID screeningId, UUID callerId) {
    auditStaffRead(gymId, clientId, callerId, "client.screenings.read");
    return screenings
        .find(clientId, screeningId)
        .orElseThrow(() -> DomainException.notFound("Resource not found."));
  }

  private void auditStaffRead(UUID gymId, UUID clientId, UUID callerId, String action) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!grant.self()) {
      audit.record(
          AuditEntry.of(gymId, callerId, grant.actorRole(), action, ENTITY, clientId, null));
    }
  }
}
