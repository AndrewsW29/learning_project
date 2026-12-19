package com.gym.client.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScreeningServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();
  private static final UUID CLIENT = UUID.randomUUID();
  private static final UUID OWNER = UUID.randomUUID();
  private static final UUID COACH = UUID.randomUUID();

  private final List<Screening> stored = new ArrayList<>();
  private final List<AuditEntry> audited = new ArrayList<>();

  private final ScreeningRepository repository =
      new ScreeningRepository() {
        @Override
        public void add(Screening screening) {
          stored.add(screening);
        }

        @Override
        public Optional<Screening> find(UUID clientId, UUID screeningId) {
          return stored.stream().filter(s -> s.id().equals(screeningId)).findFirst();
        }

        @Override
        public List<Screening> list(UUID clientId, Cursor after, int limit) {
          return List.copyOf(stored);
        }

        @Override
        public Optional<Screening> latest(UUID clientId) {
          return stored.isEmpty() ? Optional.empty() : Optional.of(stored.get(stored.size() - 1));
        }

        @Override
        public void saveClearance(Screening screening) {}
      };

  private final ClientAccess access =
      (clientId, userId) -> {
        if (!userId.equals(OWNER) && !userId.equals(COACH)) {
          throw DomainException.notFound("Resource not found.");
        }
        return userId.equals(OWNER)
            ? new ClientAccess.Grant("client", true)
            : new ClientAccess.Grant("trainer", false);
      };

  private final ScreeningService service =
      new ScreeningService(
          access, repository, new AuditLogger(audited::add), Clock.fixed(NOW, ZoneOffset.UTC));

  private static Map<String, Object> answers(boolean yes) {
    Map<String, Object> map = new HashMap<>();
    Screening.PAR_Q_QUESTIONS.forEach(q -> map.put(q, yes));
    return map;
  }

  @Test
  void submittingStoresTheScreeningForTheOwnerAndTheirCoach() {
    Screening byOwner = service.submit(GYM, CLIENT, OWNER, null, answers(false), NOW, "Chris");
    Screening byCoach = service.submit(GYM, CLIENT, COACH, null, answers(true), NOW, "Chris");

    assertThat(stored).containsExactly(byOwner, byCoach);
    assertThat(byCoach.clearanceRequired()).isTrue();
  }

  @Test
  void aStrangerIsNotFoundAndNothingIsStored() {
    assertThatThrownBy(
            () -> service.submit(GYM, CLIENT, UUID.randomUUID(), null, answers(false), NOW, "C"))
        .isInstanceOf(DomainException.class);
    assertThat(stored).isEmpty();
  }

  @Test
  void invalidAnswersAreRejectedBeforeStoring() {
    assertThatThrownBy(() -> service.submit(GYM, CLIENT, OWNER, null, Map.of("q1", true), NOW, "C"))
        .isInstanceOf(DomainException.class);
    assertThat(stored).isEmpty();
  }

  @Test
  void onlyStaffReadsAreAudited() {
    Screening s = service.submit(GYM, CLIENT, OWNER, null, answers(false), NOW, "Chris");

    service.list(GYM, CLIENT, OWNER, null, 10);
    service.get(GYM, CLIENT, s.id(), OWNER);
    assertThat(audited).isEmpty();

    service.list(GYM, CLIENT, COACH, null, 10);
    service.get(GYM, CLIENT, s.id(), COACH);
    assertThat(audited)
        .hasSize(2)
        .allSatisfy(e -> assertThat(e.action()).isEqualTo("client.screenings.read"));
  }

  @Test
  void aMissingScreeningIsNotFound() {
    assertThatThrownBy(() -> service.get(GYM, CLIENT, UUID.randomUUID(), OWNER))
        .isInstanceOf(DomainException.class);
  }
}
