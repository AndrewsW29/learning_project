package com.gym.compliance.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditEntryTest {

  private static final UUID GYM = UUID.randomUUID();
  private static final UUID USER = UUID.randomUUID();

  @Test
  void staffReadNeedsNoReason() {
    AuditEntry entry =
        AuditEntry.of(GYM, USER, Roles.TRAINER, "client.read", "client_profiles", null, null);

    assertThat(entry.action()).isEqualTo("client.read");
    assertThat(entry.reason()).isNull();
  }

  @Test
  void platformSupportAccessNeedsAReason() {
    assertThatThrownBy(
            () ->
                AuditEntry.of(
                    GYM,
                    USER,
                    Roles.PLATFORM_ADMIN,
                    "support_access",
                    "client_profiles",
                    null,
                    null))
        .isInstanceOf(DomainException.class)
        .hasMessageContaining("reason");
    assertThatThrownBy(
            () ->
                AuditEntry.of(
                    GYM,
                    USER,
                    Roles.PLATFORM_ADMIN,
                    "support_access",
                    "client_profiles",
                    null,
                    "  "))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void platformSupportAccessWithAReasonIsAccepted() {
    AuditEntry entry =
        AuditEntry.of(
            GYM,
            USER,
            Roles.PLATFORM_ADMIN,
            "support_access",
            "client_profiles",
            null,
            "Ticket 4411");

    assertThat(entry.reason()).isEqualTo("Ticket 4411");
  }

  @Test
  void actionIsRequired() {
    assertThatThrownBy(() -> AuditEntry.of(GYM, USER, Roles.TRAINER, " ", null, null, null))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void metadataNeverHoldsHealthValues() {
    AuditEntry entry =
        AuditEntry.of(GYM, USER, Roles.TRAINER, "client.read", "body_checkins", null, null)
            .with(Map.of("path", "/clients/1"));

    assertThat(entry.metadata()).containsEntry("path", "/clients/1");
  }
}
