package com.gym.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.identity.domain.User.ProfileChange;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserTest {

  private static final Instant THEN = Instant.parse("2026-12-01T10:00:00Z");
  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private final User chris =
      new User(
          UUID.randomUUID(),
          "c@example.com",
          "Chris Client",
          "Chris",
          "+1555",
          "en",
          null,
          THEN,
          THEN);

  private static ProfileChange nothing() {
    return new ProfileChange(
        Change.keep(), Change.keep(), Change.keep(), Change.keep(), Change.keep());
  }

  private static ProfileChange units(String value) {
    return new ProfileChange(
        Change.keep(), Change.keep(), Change.keep(), Change.keep(), Change.set(value));
  }

  @Test
  void nothingSentChangesNothingButTheTimestamp() {
    User updated = chris.update(nothing(), NOW);

    assertThat(updated)
        .isEqualTo(
            new User(
                chris.id(),
                chris.email(),
                "Chris Client",
                "Chris",
                "+1555",
                "en",
                null,
                THEN,
                NOW));
  }

  @Test
  void unitsAreSetAndCanBeClearedBack() {
    assertThat(chris.update(units("imperial"), NOW).displayUnits()).isEqualTo("imperial");
    assertThat(chris.update(units("imperial"), NOW).update(units(null), NOW).displayUnits())
        .isNull();
  }

  @Test
  void anUnknownUnitNamesItsField() {
    assertThatThrownBy(() -> chris.update(units("stone"), NOW))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.field()).isEqualTo("display_units"));
  }

  @Test
  void aNullOrBlankPhoneAndPreferredNameClearTheValue() {
    ProfileChange clear =
        new ProfileChange(
            Change.keep(), Change.set("  "), Change.set(null), Change.keep(), Change.keep());

    User updated = chris.update(clear, NOW);

    assertThat(updated.preferredName()).isNull();
    assertThat(updated.phone()).isNull();
  }

  @Test
  void theNameCannotBeBlankAndIsTrimmed() {
    ProfileChange blank =
        new ProfileChange(
            Change.set(" "), Change.keep(), Change.keep(), Change.keep(), Change.keep());
    ProfileChange padded =
        new ProfileChange(
            Change.set("  Chris C "), Change.keep(), Change.keep(), Change.keep(), Change.keep());

    assertThatThrownBy(() -> chris.update(blank, NOW))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.field()).isEqualTo("full_name"));
    assertThat(chris.update(padded, NOW).fullName()).isEqualTo("Chris C");
  }

  @Test
  void theLanguageMustLookLikeACode() {
    ProfileChange good =
        new ProfileChange(
            Change.keep(), Change.keep(), Change.keep(), Change.set("es-MX"), Change.keep());
    ProfileChange bad =
        new ProfileChange(
            Change.keep(), Change.keep(), Change.keep(), Change.set("English"), Change.keep());

    assertThat(chris.update(good, NOW).locale()).isEqualTo("es-MX");
    assertThatThrownBy(() -> chris.update(bad, NOW))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.field()).isEqualTo("locale"));
  }
}
