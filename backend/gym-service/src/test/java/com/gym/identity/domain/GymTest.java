package com.gym.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;

class GymTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private static Gym open(String slug, String timezone, String country, String units) {
    return Gym.open("Iron Works", slug, timezone, country, units, null, NOW);
  }

  @Test
  void aNewGymTakesDefaultsForWhatIsOmitted() {
    Gym gym = open("iron-works", null, null, null);

    assertThat(gym.timezone()).isEqualTo("UTC");
    assertThat(gym.defaultUnits()).isEqualTo("metric");
    assertThat(gym.settings()).isEmpty();
    assertThat(gym.countryCode()).isNull();
    assertThat(gym.createdAt()).isEqualTo(NOW);
  }

  @Test
  void theNameIsTrimmed() {
    assertThat(Gym.open("  Iron Works ", "iron", null, null, null, null, NOW).name())
        .isEqualTo("Iron Works");
  }

  @Test
  void aBlankNameIsRejected() {
    assertThatThrownBy(() -> Gym.open(" ", "iron", null, null, null, null, NOW))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void aBadSlugIsRejected() {
    assertThatThrownBy(() -> open("Not A Slug", null, null, null))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> open(null, null, null, null)).isInstanceOf(DomainException.class);
  }

  @Test
  void anUnknownTimezoneCountryOrUnitIsRejected() {
    assertThatThrownBy(() -> open("iron", "Mars/Base", null, null))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> open("iron", null, "usa", null)).isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> open("iron", null, null, "stone")).isInstanceOf(DomainException.class);
  }

  @Test
  void changeKeepsWhatIsNullAndNeverTouchesTheSlug() {
    Gym gym = open("iron", "America/Chicago", "US", "metric");
    Instant later = NOW.plusSeconds(60);

    Gym changed = gym.change("Renamed", null, null, "imperial", Map.of("week", "monday"), later);

    assertThat(changed.name()).isEqualTo("Renamed");
    assertThat(changed.slug()).isEqualTo("iron");
    assertThat(changed.timezone()).isEqualTo("America/Chicago");
    assertThat(changed.countryCode()).isEqualTo("US");
    assertThat(changed.defaultUnits()).isEqualTo("imperial");
    assertThat(changed.settings()).containsEntry("week", "monday");
    assertThat(changed.createdAt()).isEqualTo(NOW);
    assertThat(changed.updatedAt()).isEqualTo(later);
  }

  @Test
  void changeValidatesLikeOpen() {
    Gym gym = open("iron", null, null, null);

    assertThatThrownBy(() -> gym.change(" ", null, null, null, null, NOW))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> gym.change(null, "Nowhere/Land", null, null, null, NOW))
        .isInstanceOf(DomainException.class);
  }
}
