package com.gym.client.application;

import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A gym admin or the client's trainer records that a professional cleared a flagged client. */
@ApplicationScoped
public class RecordClearance {

  private static final Set<String> MAY_RECORD = Set.of(Roles.GYM_ADMIN, Roles.TRAINER);
  private static final String ENTITY = "health_screenings";

  private final ClientAccess access;
  private final ScreeningRepository screenings;
  private final AuditLogger audit;
  private final Clock clock;

  @Inject
  public RecordClearance(ClientAccess access, ScreeningRepository screenings, AuditLogger audit) {
    this(access, screenings, audit, Clock.systemUTC());
  }

  RecordClearance(
      ClientAccess access, ScreeningRepository screenings, AuditLogger audit, Clock clock) {
    this.access = access;
    this.screenings = screenings;
    this.audit = audit;
    this.clock = clock;
  }

  public Screening record(
      UUID gymId, UUID clientId, UUID screeningId, UUID callerId, String note, Instant recordedAt) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!MAY_RECORD.contains(grant.actorRole())) {
      throw DomainException.forbidden(
          "Only a gym admin or the client's trainer can record clearance.");
    }
    Screening cleared =
        screenings
            .find(clientId, screeningId)
            .orElseThrow(() -> DomainException.notFound("Resource not found."))
            .recordClearance(note, recordedAt, clock.instant());
    screenings.saveClearance(cleared);
    audit.record(
        AuditEntry.of(
                gymId,
                callerId,
                grant.actorRole(),
                "client.clearance.recorded",
                ENTITY,
                clientId,
                null)
            .with(Map.of("screening_id", screeningId.toString())));
    return cleared;
  }
}
