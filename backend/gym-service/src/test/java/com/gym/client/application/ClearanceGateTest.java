package com.gym.client.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClearanceGateTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID CLIENT = UUID.randomUUID();

  private Optional<Screening> latest = Optional.empty();

  private final ScreeningRepository repository =
      new ScreeningRepository() {
        @Override
        public void add(Screening screening) {}

        @Override
        public Optional<Screening> find(UUID clientId, UUID screeningId) {
          return Optional.empty();
        }

        @Override
        public List<Screening> list(UUID clientId, Cursor after, int limit) {
          return List.of();
        }

        @Override
        public Optional<Screening> latest(UUID clientId) {
          return latest;
        }

        @Override
        public void saveClearance(Screening screening) {}
      };

  private final ClearanceGate gate = new ClearanceGate(repository);

  private static Screening screening(boolean required, Instant clearedAt) {
    return new Screening(
        UUID.randomUUID(),
        UUID.randomUUID(),
        CLIENT,
        "par_q_plus",
        Map.of(),
        required,
        required,
        clearedAt,
        clearedAt == null ? null : "ok",
        NOW,
        "C",
        NOW);
  }

  @Test
  void aClientWithNoScreeningIsNotBlocked() {
    assertThat(gate.isBlocked(CLIENT)).isFalse();
  }

  @Test
  void aFlaggedUnclearedScreeningBlocksAndClearanceLiftsIt() {
    latest = Optional.of(screening(true, null));
    assertThat(gate.isBlocked(CLIENT)).isTrue();

    latest = Optional.of(screening(true, NOW));
    assertThat(gate.isBlocked(CLIENT)).isFalse();
  }

  @Test
  void aCleanScreeningNeverBlocks() {
    latest = Optional.of(screening(false, null));
    assertThat(gate.isBlocked(CLIENT)).isFalse();
  }
}
