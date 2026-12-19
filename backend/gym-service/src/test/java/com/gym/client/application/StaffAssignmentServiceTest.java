package com.gym.client.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.client.domain.StaffAssignment;
import com.gym.client.domain.StaffAssignmentRepository;
import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StaffAssignmentServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();
  private static final UUID CLIENT = UUID.randomUUID();
  private static final UUID ADMIN = UUID.randomUUID();
  private static final UUID OWNER = UUID.randomUUID();
  private static final UUID TOM = UUID.randomUUID();

  private final List<StaffAssignment> stored = new ArrayList<>();
  private final List<AuditEntry> audited = new ArrayList<>();
  private final Map<UUID, String> roles = Map.of(TOM, "trainer");

  private final StaffAssignmentRepository repository =
      new StaffAssignmentRepository() {
        @Override
        public Optional<String> activeRoleOf(UUID gymId, UUID staffMembershipId) {
          return Optional.ofNullable(roles.get(staffMembershipId));
        }

        @Override
        public boolean hasOpenAssignment(UUID clientId, UUID staffMembershipId, String role) {
          return stored.stream()
              .anyMatch(a -> a.staffMembershipId().equals(staffMembershipId) && a.endsOn() == null);
        }

        @Override
        public void add(StaffAssignment assignment) {
          stored.add(assignment);
        }

        @Override
        public Optional<StaffAssignment> find(UUID clientId, UUID assignmentId) {
          return stored.stream().filter(a -> a.id().equals(assignmentId)).findFirst();
        }

        @Override
        public void save(StaffAssignment assignment) {
          stored.replaceAll(a -> a.id().equals(assignment.id()) ? assignment : a);
        }

        @Override
        public List<StaffAssignment> list(UUID clientId, Cursor after, int limit) {
          return List.copyOf(stored);
        }
      };

  private final ClientAccess access =
      (clientId, userId) ->
          userId.equals(OWNER)
              ? new ClientAccess.Grant("client", true)
              : new ClientAccess.Grant("gym_admin", false);

  private final AuditLogger audit = new AuditLogger(audited::add);

  private final StaffAssignmentService service =
      new StaffAssignmentService(access, repository, audit, Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void assigningStoresAnOpenAssignmentStartingToday() {
    StaffAssignment a = service.assign(GYM, CLIENT, ADMIN, TOM, "trainer", null, null);

    assertThat(stored).containsExactly(a);
    assertThat(a.startsOn()).isEqualTo(LocalDate.of(2026, 12, 19));
  }

  @Test
  void aMissingOrWrongStaffMemberIsRejectedAndNothingIsStored() {
    assertThatThrownBy(() -> service.assign(GYM, CLIENT, ADMIN, null, "trainer", null, null))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(
            () -> service.assign(GYM, CLIENT, ADMIN, UUID.randomUUID(), "trainer", null, null))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> service.assign(GYM, CLIENT, ADMIN, TOM, "nutritionist", null, null))
        .isInstanceOf(DomainException.class);
    assertThat(stored).isEmpty();
  }

  @Test
  void aSecondOpenAssignmentForTheSamePersonIsRejected() {
    service.assign(GYM, CLIENT, ADMIN, TOM, "trainer", null, null);

    assertThatThrownBy(() -> service.assign(GYM, CLIENT, ADMIN, TOM, "trainer", null, null))
        .isInstanceOf(DomainException.class);
    assertThat(stored).hasSize(1);
  }

  @Test
  void endingKeepsTheRowAndAMissingOneIsNotFound() {
    StaffAssignment a =
        service.assign(GYM, CLIENT, ADMIN, TOM, "trainer", LocalDate.of(2026, 1, 1), null);

    StaffAssignment ended = service.endOn(GYM, CLIENT, a.id(), ADMIN, LocalDate.of(2026, 6, 1));

    assertThat(stored).containsExactly(ended);
    assertThatThrownBy(() -> service.endOn(GYM, CLIENT, UUID.randomUUID(), ADMIN, null))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void aStaffReadIsAuditedButTheClientsOwnIsNot() {
    service.assign(GYM, CLIENT, ADMIN, TOM, "trainer", null, null);

    assertThat(service.list(GYM, CLIENT, OWNER, null, 10)).hasSize(1);
    assertThat(audited).isEmpty();

    service.list(GYM, CLIENT, ADMIN, null, 10);
    assertThat(audited)
        .singleElement()
        .satisfies(e -> assertThat(e.action()).isEqualTo("client.staff.read"));
  }
}
