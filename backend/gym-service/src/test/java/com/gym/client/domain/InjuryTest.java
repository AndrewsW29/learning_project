package com.gym.client.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InjuryTest {

  private static final UUID GYM = UUID.randomUUID();
  private static final UUID CLIENT = UUID.randomUUID();
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

  @Test
  void startsActiveByDefault() {
    Injury injury = Injury.record(GYM, CLIENT, "shoulder", "left", null, "impingement", null);

    assertThat(injury.status()).isEqualTo(InjuryStatus.ACTIVE);
    assertThat(injury.region()).isEqualTo(BodyRegion.SHOULDER);
    assertThat(injury.side()).isEqualTo("left");
    assertThat(injury.resolvedOn()).isNull();
  }

  @Test
  void anUnknownBodyPartIsRejected() {
    assertThatThrownBy(() -> Injury.record(GYM, CLIENT, "elbowx", null, null, null, null))
        .isInstanceOf(DomainException.class)
        .hasMessageContaining("body part");
  }

  @Test
  void aBodyPartIsRequired() {
    assertThatThrownBy(() -> Injury.record(GYM, CLIENT, " ", null, null, null, null))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void anUnknownSideOrStatusIsRejected() {
    assertThatThrownBy(() -> Injury.record(GYM, CLIENT, "knee", "middle", null, null, null))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> Injury.record(GYM, CLIENT, "knee", null, "healed", null, null))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void resolvingSetsTheResolvedDateAndReopeningClearsIt() {
    Injury injury = Injury.record(GYM, CLIENT, "knee", null, "recovering", null, null);

    Injury resolved = injury.change(null, "resolved", null, null, TODAY);
    assertThat(resolved.status()).isEqualTo(InjuryStatus.RESOLVED);
    assertThat(resolved.resolvedOn()).isEqualTo(TODAY);

    Injury reopened = resolved.change(null, "active", null, null, TODAY);
    assertThat(reopened.resolvedOn()).isNull();
  }

  @Test
  void changeKeepsWhatIsNotSent() {
    Injury injury = Injury.record(GYM, CLIENT, "knee", "right", null, "sore", null);

    Injury updated = injury.change(null, null, "better", null, TODAY);

    assertThat(updated.side()).isEqualTo("right");
    assertThat(updated.notes()).isEqualTo("better");
  }
}
