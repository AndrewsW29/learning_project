package com.gym.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.compliance.application.Notifier;
import com.gym.compliance.application.PushGateway;
import com.gym.compliance.domain.DeviceToken;
import com.gym.compliance.domain.DeviceTokenRepository;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationKind;
import com.gym.compliance.domain.NotificationRepository;
import com.gym.identity.domain.Gym;
import com.gym.identity.domain.GymRepository;
import com.gym.identity.domain.Member;
import com.gym.identity.domain.MemberRepository;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MemberServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();

  private static final class Members implements MemberRepository {
    final Map<UUID, Member> byId = new LinkedHashMap<>();

    @Override
    public Member invite(UUID gymId, String email, String fullName, String role) {
      if (byId.values().stream().anyMatch(m -> m.email().equals(email))) {
        throw DomainException.conflict("already a member");
      }
      Member m =
          new Member(
              UUID.randomUUID(),
              gymId,
              UUID.randomUUID(),
              role,
              "invited",
              NOW,
              null,
              NOW,
              NOW,
              email,
              fullName,
              null,
              null);
      byId.put(m.id(), m);
      return m;
    }

    @Override
    public List<Member> list(UUID gymId, String role, String status, Cursor after, int limit) {
      return byId.values().stream().filter(m -> role == null || m.role().equals(role)).toList();
    }

    @Override
    public Optional<Member> find(UUID gymId, UUID membershipId) {
      return Optional.ofNullable(byId.get(membershipId));
    }

    @Override
    public void save(Member member) {
      byId.put(member.id(), member);
    }
  }

  private static final class Gyms implements GymRepository {
    boolean exists = true;

    @Override
    public void open(Gym gym, String firstAdminEmail) {}

    @Override
    public List<Gym> list(String query, Cursor after, int limit) {
      return List.of();
    }

    @Override
    public Optional<Gym> find(UUID id) {
      return exists
          ? Optional.of(Gym.open("Iron Works", "iron", null, null, null, null, NOW))
          : Optional.empty();
    }

    @Override
    public void save(Gym gym) {}

    @Override
    public boolean softDelete(UUID id, Instant when) {
      return false;
    }
  }

  private final List<Notification> sent = new ArrayList<>();
  private final Members members = new Members();
  private final Gyms gyms = new Gyms();
  private final Notifier notifier =
      new Notifier(
          new NotificationRepository() {
            @Override
            public void append(Notification notification) {
              sent.add(notification);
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
          (PushGateway) (token, title, body) -> {});
  private final MemberService service =
      new MemberService(members, gyms, notifier, Clock.fixed(NOW, ZoneOffset.UTC));

  @Test
  void invitingAddsTheMemberAndNotifiesThem() {
    Member invited = service.invite(GYM, " Tom@Example.com ", " Tom Trainer ", "trainer");

    assertThat(invited.email()).isEqualTo("tom@example.com");
    assertThat(invited.fullName()).isEqualTo("Tom Trainer");
    assertThat(sent)
        .singleElement()
        .satisfies(
            n -> {
              assertThat(n.kind()).isEqualTo(NotificationKind.STAFF_INVITED);
              assertThat(n.userId()).isEqualTo(invited.userId());
              assertThat(n.body()).contains("Iron Works").contains("trainer");
            });
  }

  @Test
  void aMissingGymNameStillSendsTheInvitation() {
    gyms.exists = false;

    service.invite(GYM, "t@example.com", "Tom", "nutritionist");

    assertThat(sent.get(0).body()).contains("your gym");
  }

  @Test
  void aRepeatInviteIsAConflictAndSendsNothingMore() {
    service.invite(GYM, "t@example.com", "Tom", "trainer");

    assertThatThrownBy(() -> service.invite(GYM, "t@example.com", "Tom", "trainer"))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.CONFLICT));
    assertThat(sent).hasSize(1);
  }

  @Test
  void aBlankNameOrAClientRoleIsRejectedBeforeAnythingIsStored() {
    assertThatThrownBy(() -> service.invite(GYM, "t@example.com", " ", "trainer"))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> service.invite(GYM, "t@example.com", "Tom", "client"))
        .isInstanceOf(DomainException.class);
    assertThat(members.byId).isEmpty();
  }

  @Test
  void listFiltersByRoleAndRejectsAnUnknownStatus() {
    service.invite(GYM, "a@example.com", "A", "trainer");
    service.invite(GYM, "b@example.com", "B", "nutritionist");

    assertThat(service.list(GYM, "trainer", null, null, 10)).hasSize(1);
    assertThatThrownBy(() -> service.list(GYM, null, "vanished", null, 10))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void updateChangesTheStoredMemberAndAMissingOneIsNotFound() {
    Member invited = service.invite(GYM, "t@example.com", "Tom", "trainer");

    Member ended = service.update(GYM, invited.id(), new Member.Change(null, "ended", null));

    assertThat(members.byId.get(invited.id()).status()).isEqualTo("ended");
    assertThat(ended.endedAt()).isEqualTo(NOW);
    assertThatThrownBy(() -> service.get(GYM, UUID.randomUUID()))
        .isInstanceOf(DomainException.class);
  }
}
