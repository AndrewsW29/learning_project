package com.gym.client.application;

import com.gym.client.domain.Client;
import com.gym.client.domain.ClientRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Creating, finding, changing and removing clients. Roles are checked at the API; access per client
 * here.
 */
@ApplicationScoped
public class ClientService {

  private static final String ENTITY = "client_profiles";

  private final ClientAccess access;
  private final ClientRepository clients;
  private final AuditLogger audit;
  private final Clock clock;

  @Inject
  public ClientService(ClientAccess access, ClientRepository clients, AuditLogger audit) {
    this(access, clients, audit, Clock.systemUTC());
  }

  ClientService(ClientAccess access, ClientRepository clients, AuditLogger audit, Clock clock) {
    this.access = access;
    this.clients = clients;
    this.audit = audit;
    this.clock = clock;
  }

  public Client create(UUID gymId, UUID callerId, Client.NewClient input) {
    UUID id = clients.create(gymId, callerId, input.checked(today()));
    return load(gymId, id);
  }

  public List<Client> list(
      UUID gymId,
      UUID callerId,
      ClientRepository.Filter filter,
      ClientRepository.Cursor after,
      int limit) {
    return clients.list(gymId, callerId, filter, after, limit);
  }

  public Client get(UUID gymId, UUID clientId, UUID callerId) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!grant.self()) {
      record(gymId, callerId, grant, "client.read", clientId);
    }
    return load(gymId, clientId);
  }

  public Client updateAsStaff(UUID gymId, UUID clientId, UUID callerId, Client.StaffChange change) {
    access.require(clientId, callerId);
    return save(load(gymId, clientId).change(change, today(), clock.instant()));
  }

  public Client updateAsSelf(UUID gymId, UUID clientId, UUID callerId, Client.SelfChange change) {
    access.require(clientId, callerId);
    return save(load(gymId, clientId).change(change.asStaffChange(), today(), clock.instant()));
  }

  /** Whether the caller is the client themself (they get the narrower update). */
  public boolean isSelf(UUID clientId, UUID callerId) {
    return access.require(clientId, callerId).self();
  }

  public void remove(UUID gymId, UUID clientId, UUID callerId) {
    ClientAccess.Grant grant = access.require(clientId, callerId);
    if (!clients.softDelete(gymId, clientId, clock.instant())) {
      throw DomainException.notFound("Resource not found.");
    }
    record(gymId, callerId, grant, "client.deleted", clientId);
  }

  private Client save(Client client) {
    clients.save(client);
    return client;
  }

  private Client load(UUID gymId, UUID clientId) {
    return clients
        .find(gymId, clientId)
        .orElseThrow(() -> DomainException.notFound("Resource not found."));
  }

  private void record(
      UUID gymId, UUID callerId, ClientAccess.Grant grant, String action, UUID clientId) {
    String role = grant.actorRole() == null ? Roles.GYM_ADMIN : grant.actorRole();
    audit.record(AuditEntry.of(gymId, callerId, role, action, ENTITY, clientId, null));
  }

  private LocalDate today() {
    Instant now = clock.instant();
    return now.atZone(ZoneOffset.UTC).toLocalDate();
  }
}
