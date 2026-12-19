package com.gym.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.identity.domain.Member.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MemberTest {

  private static final Instant THEN = Instant.parse("2026-12-01T10:00:00Z");
  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private static Member member(String role, String status) {
    return new Member(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        role,
        status,
        THEN,
        null,
        THEN,
        THEN,
        "t@example.com",
        "Tom",
        null,
        null);
  }

  private static void assertInvalid(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.field()).isEqualTo(field));
  }

  @Test
  void onlyStaffRolesCanBeInvited() {
    assertThat(Member.staffRole("trainer")).isEqualTo("trainer");
    assertInvalid(() -> Member.staffRole("client"), "role");
    assertInvalid(() -> Member.staffRole("boss"), "role");
    assertInvalid(() -> Member.staffRole(null), "role");
  }

  @Test
  void emailsAreTrimmedAndLowerCased() {
    assertThat(Member.emailOf("  Tom@Example.COM ")).isEqualTo("tom@example.com");
    assertInvalid(() -> Member.emailOf("  "), "email");
    assertInvalid(() -> Member.emailOf(null), "email");
  }

  @Test
  void anUnknownStatusIsRejectedAndNullMeansNoFilter() {
    assertThat(Member.statusOf(null)).isNull();
    assertThat(Member.statusOf("paused")).isEqualTo("paused");
    assertInvalid(() -> Member.statusOf("vanished"), "status");
  }

  @Test
  void endingStampsTheDateOnceAndReactivatingClearsIt() {
    Member ended = member("trainer", "active").change(new Change(null, "ended", null), NOW);

    assertThat(ended.endedAt()).isEqualTo(NOW);
    assertThat(ended.change(new Change(null, "ended", null), NOW.plusSeconds(9)).endedAt())
        .isEqualTo(NOW);
    assertThat(ended.change(new Change(null, "active", null), NOW).endedAt()).isNull();
  }

  @Test
  void anExplicitEndDateWins() {
    Instant chosen = Instant.parse("2026-12-31T00:00:00Z");

    assertThat(member("trainer", "active").change(new Change(null, "ended", chosen), NOW).endedAt())
        .isEqualTo(chosen);
  }

  @Test
  void staffRolesSwapButNeverToOrFromClient() {
    assertThat(
            member("trainer", "active").change(new Change("nutritionist", null, null), NOW).role())
        .isEqualTo("nutritionist");
    assertInvalid(
        () -> member("trainer", "active").change(new Change("client", null, null), NOW), "role");
    assertInvalid(
        () -> member("client", "active").change(new Change("trainer", null, null), NOW), "role");
  }
}
