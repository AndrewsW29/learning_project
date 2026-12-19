package com.gym.client.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.client.domain.Client;
import com.gym.client.domain.Client.NewClient;
import com.gym.client.domain.Client.Person;
import com.gym.client.domain.ClientRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.compliance.domain.AuditLogRepository;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClientServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();
  private static final UUID ADMIN = UUID.randomUUID();
  private static final UUID OWNER = UUID.randomUUID();

  private final Map<UUID, Client> stored = new LinkedHashMap<>();
  private final List<AuditEntry> audited = new ArrayList<>();

  private final ClientRepository repository =
      new ClientRepository() {
        @Override
        public UUID create(UUID gymId, UUID creatorUserId, NewClient n) {
          UUID id = UUID.randomUUID();
          stored.put(
              id,
              new Client(
                  id,
                  gymId,
                  UUID.randomUUID(),
                  OWNER,
                  n.dateOfBirth(),
                  n.sexForFormulas(),
                  n.genderIdentity(),
                  n.heightCm(),
                  n.trainingExperience(),
                  n.daysPerWeek(),
                  n.equipmentAccess(),
                  n.activityLevel(),
                  null,
                  null,
                  null,
                  NOW,
                  NOW,
                  n.person(),
                  "active",
                  List.of()));
          return id;
        }

        @Override
        public Optional<Client> find(UUID gymId, UUID clientId) {
          return Optional.ofNullable(stored.get(clientId));
        }

        @Override
        public List<Client> list(
            UUID gymId, UUID callerUserId, Filter filter, Cursor after, int limit) {
          return List.copyOf(stored.values());
        }

        @Override
        public void save(Client client) {
          stored.put(client.id(), client);
        }

        @Override
        public boolean softDelete(UUID gymId, UUID clientId, Instant when) {
          return stored.remove(clientId) != null;
        }
      };

  private final ClientAccess access =
      (clientId, userId) -> {
        if (!stored.containsKey(clientId)) {
          throw DomainException.notFound("Resource not found.");
        }
        return userId.equals(OWNER)
            ? new ClientAccess.Grant("client", true)
            : new ClientAccess.Grant("gym_admin", false);
      };

  private final AuditLogger audit =
      new AuditLogger(
          new AuditLogRepository() {
            @Override
            public void append(AuditEntry entry) {
              audited.add(entry);
            }
          });

  private final ClientService service =
      new ClientService(access, repository, audit, Clock.fixed(NOW, ZoneOffset.UTC));

  private Client created() {
    return service.create(
        GYM,
        ADMIN,
        new NewClient(
            new Person("c@example.com", "Chris", null, null),
            LocalDate.of(1994, 3, 18),
            "male",
            null,
            178.0,
            null,
            null,
            null,
            null,
            null,
            null,
            null));
  }

  private static Client.StaffChange heightOnly(double height) {
    return new Client.StaffChange(
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.set(height),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep());
  }

  @Test
  void createValidatesBeforeStoring() {
    assertThatThrownBy(
            () ->
                service.create(
                    GYM,
                    ADMIN,
                    new NewClient(
                        new Person("c@example.com", "Chris", null, null),
                        LocalDate.of(1994, 3, 18),
                        "male",
                        null,
                        90.0,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null)))
        .isInstanceOf(DomainException.class);
    assertThat(stored).isEmpty();
  }

  @Test
  void aStaffReadIsAuditedButTheClientsOwnIsNot() {
    Client c = created();

    service.get(GYM, c.id(), OWNER);
    assertThat(audited).isEmpty();

    service.get(GYM, c.id(), ADMIN);
    assertThat(audited)
        .singleElement()
        .satisfies(
            e -> {
              assertThat(e.action()).isEqualTo("client.read");
              assertThat(e.clientId()).isEqualTo(c.id());
            });
  }

  @Test
  void staffUpdateStoresTheChangeAndSelfUpdateIsNarrow() {
    Client c = created();

    assertThat(service.updateAsStaff(GYM, c.id(), ADMIN, heightOnly(181.0)).heightCm())
        .isEqualTo(181.0);
    assertThat(service.isSelf(c.id(), OWNER)).isTrue();
    assertThat(service.isSelf(c.id(), ADMIN)).isFalse();

    Client self =
        service.updateAsSelf(
            GYM,
            c.id(),
            OWNER,
            new Client.SelfChange(Change.set(5), Change.keep(), Change.keep(), Change.keep()));
    assertThat(self.daysPerWeek()).isEqualTo(5);
    assertThat(self.heightCm()).isEqualTo(181.0);
  }

  @Test
  void removeDeletesAndAuditsAndAMissingClientIsNotFound() {
    Client c = created();

    service.remove(GYM, c.id(), ADMIN);

    assertThat(audited)
        .singleElement()
        .satisfies(e -> assertThat(e.action()).isEqualTo("client.deleted"));
    assertThatThrownBy(() -> service.remove(GYM, c.id(), ADMIN))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> service.get(GYM, UUID.randomUUID(), ADMIN))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void listReturnsWhatTheRepositoryAllows() {
    created();

    assertThat(service.list(GYM, ADMIN, new ClientRepository.Filter(null, null, null), null, 10))
        .hasSize(1);
  }
}
