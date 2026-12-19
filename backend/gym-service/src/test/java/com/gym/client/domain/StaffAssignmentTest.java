package com.gym.client.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StaffAssignmentTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 19);
  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private static StaffAssignment start(
      String role, String memberRole, LocalDate from, LocalDate to) {
    return StaffAssignment.start(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        role,
        memberRole,
        from,
        to,
        TODAY,
        NOW);
  }

  private static void assertInvalid(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.field()).isEqualTo(field));
  }

  @Test
  void startsTodayByDefaultAndIsOpen() {
    StaffAssignment a = start("trainer", "trainer", null, null);

    assertThat(a.startsOn()).isEqualTo(TODAY);
    assertThat(a.endsOn()).isNull();
    assertThat(a.activeOn(TODAY)).isTrue();
    assertThat(a.activeOn(TODAY.minusDays(1))).isFalse();
  }

  @Test
  void theRoleMustBeStaffAndMatchTheMembership() {
    assertInvalid(() -> start("gym_admin", "gym_admin", null, null), "assignment_role");
    assertInvalid(() -> start(null, "trainer", null, null), "assignment_role");
    assertInvalid(() -> start("trainer", "nutritionist", null, null), "staff_membership_id");
    assertInvalid(() -> start("trainer", null, null, null), "staff_membership_id");
  }

  @Test
  void anEndBeforeTheStartIsRejected() {
    assertInvalid(() -> start("trainer", "trainer", TODAY, TODAY.minusDays(1)), "ends_on");
    assertThat(start("trainer", "trainer", TODAY, TODAY).endsOn()).isEqualTo(TODAY);
  }

  @Test
  void endingAndReopening() {
    StaffAssignment a = start("trainer", "trainer", LocalDate.of(2026, 1, 1), null);

    StaffAssignment ended = a.endOn(LocalDate.of(2026, 6, 1));
    assertThat(ended.activeOn(TODAY)).isFalse();
    assertThat(ended.activeOn(LocalDate.of(2026, 6, 1))).isTrue();
    assertThat(ended.endOn(null).activeOn(TODAY)).isTrue();
    assertInvalid(() -> a.endOn(LocalDate.of(2025, 12, 31)), "ends_on");
  }
}
