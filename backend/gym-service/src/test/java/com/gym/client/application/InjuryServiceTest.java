package com.gym.client.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.client.domain.Injury;
import com.gym.client.domain.InjuryRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.application.Notifier;
import com.gym.compliance.application.PushGateway;
import com.gym.compliance.domain.AuditEntry;
import com.gym.compliance.domain.AuditLogRepository;
import com.gym.compliance.domain.DeviceToken;
import com.gym.compliance.domain.DeviceTokenRepository;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationRepository;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InjuryServiceTest {

  private static final UUID GYM = UUID.randomUUID();
  private static final UUID CLIENT = UUID.randomUUID();
  private static final UUID CLIENT_USER = UUID.randomUUID();
  private static final UUID COACH = UUID.randomUUID();
  private static final Clock CLOCK =
      Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC);

  private ClientAccess.Grant grant = new ClientAccess.Grant("client", true);
  private boolean denied;
  private List<UUID> staff = List.of(COACH);
  private final List<Injury> stored = new ArrayList<>();
  private final List<Notification> sent = new ArrayList<>();
  private final List<AuditEntry> audited = new ArrayList<>();

  private final InjuryService service =
      new InjuryService(
          (clientId, userId) -> {
            if (denied) {
              throw DomainException.notFound("Resource not found.");
            }
            return grant;
          },
          new ClientDirectory() {
            @Override
            public List<UUID> assignedStaffUserIds(UUID clientId) {
              return staff;
            }

            @Override
            public String displayName(UUID clientId) {
              return "Chris";
            }
          },
          new InjuryRepository() {
            @Override
            public void add(Injury injury) {
              stored.add(injury);
            }

            @Override
            public List<Injury> list(UUID clientId, Cursor after, int limit) {
              return stored;
            }

            @Override
            public Optional<Injury> find(UUID clientId, UUID injuryId) {
              return stored.stream().filter(i -> i.id().equals(injuryId)).findFirst();
            }

            @Override
            public void save(Injury injury) {
              stored.replaceAll(i -> i.id().equals(injury.id()) ? injury : i);
            }

            @Override
            public java.util.Set<String> activeRegions(UUID clientId) {
              return java.util.Set.of();
            }
          },
          new Notifier(
              new NotificationRepository() {
                @Override
                public void append(Notification n) {
                  sent.add(n);
                }

                @Override
                public List<Notification> list(
                    UUID userId, boolean unreadOnly, Cursor after, int limit) {
                  return List.of();
                }

                @Override
                public Optional<Notification> markRead(UUID userId, UUID id) {
                  return Optional.empty();
                }
              },
              new DeviceTokenRepository() {
                @Override
                public List<DeviceToken> tokensOf(UUID userId) {
                  return List.of();
                }

                @Override
                public boolean register(UUID userId, UUID tokenId, String platform, String token) {
                  return true;
                }
              },
              (PushGateway) (token, title, body) -> {}),
          new AuditLogger((AuditLogRepository) audited::add),
          CLOCK);

  private InjuryService.NewInjury shoulder() {
    return new InjuryService.NewInjury(
        "shoulder", "left", "recovering", "avoid overhead load", null);
  }

  @Test
  void recordingAnInjuryNotifiesTheAssignedCoach() {
    Injury injury = service.record(GYM, CLIENT, CLIENT_USER, shoulder());

    assertThat(stored).containsExactly(injury);
    assertThat(sent).hasSize(1);
    assertThat(sent.get(0).userId()).isEqualTo(COACH);
    assertThat(sent.get(0).body()).contains("Chris").contains("shoulder");
    assertThat(sent.get(0).relatedId()).isEqualTo(injury.id());
  }

  @Test
  void aCoachRecordingItDoesNotNotifyThemselves() {
    grant = new ClientAccess.Grant("trainer", false);

    service.record(GYM, CLIENT, COACH, shoulder());

    assertThat(sent).isEmpty();
  }

  @Test
  void anUnknownBodyPartIsRejectedAndNothingIsStored() {
    assertThatThrownBy(
            () ->
                service.record(
                    GYM,
                    CLIENT,
                    CLIENT_USER,
                    new InjuryService.NewInjury("toe", null, null, null, null)))
        .isInstanceOf(DomainException.class);
    assertThat(stored).isEmpty();
  }

  @Test
  void aStaffReadIsAuditedButAClientReadingTheirOwnIsNot() {
    service.list(GYM, CLIENT, CLIENT_USER, null, 10);
    assertThat(audited).isEmpty();

    grant = new ClientAccess.Grant("trainer", false);
    service.list(GYM, CLIENT, COACH, null, 10);

    assertThat(audited).hasSize(1);
    assertThat(audited.get(0).action()).isEqualTo("client.injuries.read");
    assertThat(audited.get(0).clientId()).isEqualTo(CLIENT);
    assertThat(audited.get(0).actorRole()).isEqualTo("trainer");
  }

  @Test
  void resolvingStampsTodaysDate() {
    Injury injury = service.record(GYM, CLIENT, CLIENT_USER, shoulder());

    Injury resolved =
        service.update(
            GYM,
            CLIENT,
            injury.id(),
            CLIENT_USER,
            new InjuryService.InjuryChange(null, "resolved", null, null));

    assertThat(resolved.resolvedOn()).isEqualTo(LocalDate.of(2026, 12, 13));
  }

  @Test
  void anInjuryOfAnotherClientIsNotFound() {
    assertThatThrownBy(
            () ->
                service.update(
                    GYM,
                    CLIENT,
                    UUID.randomUUID(),
                    CLIENT_USER,
                    new InjuryService.InjuryChange(null, "resolved", null, null)))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void noAccessMeansNothingHappens() {
    denied = true;

    assertThatThrownBy(() -> service.record(GYM, CLIENT, CLIENT_USER, shoulder()))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> service.list(GYM, CLIENT, CLIENT_USER, null, 10))
        .isInstanceOf(DomainException.class);
    assertThat(stored).isEmpty();
    assertThat(sent).isEmpty();
  }
}
