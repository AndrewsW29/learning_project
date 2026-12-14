package com.gym.client.application;

import com.gym.client.domain.Injury;
import com.gym.client.domain.InjuryRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.application.Notifier;
import com.gym.compliance.domain.AuditEntry;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationKind;
import com.gym.shared.domain.DomainException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/** Recording and following a client's injuries. */
@ApplicationScoped
public class InjuryService {

  private static final String ENTITY = "client_injuries";

  /** What the caller may set when recording an injury. */
  public record NewInjury(
      String bodyRegion, String side, String status, String notes, LocalDate startedOn) {}

  /** What the caller may change; fields left null stay as they are. */
  public record InjuryChange(String side, String status, String notes, LocalDate startedOn) {}

  private final ClientAccess access;
  private final ClientDirectory clients;
  private final InjuryRepository injuries;
  private final Notifier notifier;
  private final AuditLogger audit;
  private final Clock clock;

  @Inject
  public InjuryService(
      ClientAccess access,
      ClientDirectory clients,
      InjuryRepository injuries,
      Notifier notifier,
      AuditLogger audit) {
    this(access, clients, injuries, notifier, audit, Clock.systemUTC());
  }

  InjuryService(
      ClientAccess access,
      ClientDirectory clients,
      InjuryRepository injuries,
      Notifier notifier,
      AuditLogger audit,
      Clock clock) {
    this.access = access;
    this.clients = clients;
    this.injuries = injuries;
    this.notifier = notifier;
    this.audit = audit;
    this.clock = clock;
  }

  public Injury record(UUID gymId, UUID clientId, UUID callerId, NewInjury input) {
    access.require(clientId, callerId);
    Injury injury =
        Injury.record(
            gymId,
            clientId,
            input.bodyRegion(),
            input.side(),
            input.status(),
            input.notes(),
            input.startedOn());
    injuries.add(injury);
    tellTheCoaches(gymId, clientId, callerId, injury);
    return injury;
  }

  public List<Injury> list(
      UUID gymId, UUID clientId, UUID callerId, InjuryRepository.Cursor after, int limit) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!grant.self()) {
      audit.record(
          AuditEntry.of(
              gymId, callerId, grant.actorRole(), "client.injuries.read", ENTITY, clientId, null));
    }
    return injuries.list(clientId, after, limit);
  }

  public Injury update(
      UUID gymId, UUID clientId, UUID injuryId, UUID callerId, InjuryChange change) {
    access.require(clientId, callerId);
    Injury injury =
        injuries
            .find(clientId, injuryId)
            .orElseThrow(() -> DomainException.notFound("Resource not found."));
    Injury updated =
        injury.change(
            change.side(),
            change.status(),
            change.notes(),
            change.startedOn(),
            LocalDate.now(clock.withZone(ZoneOffset.UTC)));
    injuries.save(updated);
    return updated;
  }

  private void tellTheCoaches(UUID gymId, UUID clientId, UUID callerId, Injury injury) {
    String name = clients.displayName(clientId);
    for (UUID staff : clients.assignedStaffUserIds(clientId)) {
      if (!staff.equals(callerId)) {
        notifier.notify(
            Notification.draft(
                gymId,
                staff,
                NotificationKind.INJURY_RECORDED,
                "New injury recorded",
                name + " recorded an injury: " + injury.region().code().replace('_', ' ') + ".",
                ENTITY,
                injury.id()));
      }
    }
  }
}
