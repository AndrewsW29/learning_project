package com.gym.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.identity.domain.Membership;
import com.gym.identity.domain.User;
import com.gym.identity.domain.UserRepository;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProfileUseCasesTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private final User chris =
      new User(UUID.randomUUID(), "c@example.com", "Chris", null, null, "en", null, NOW, NOW);
  private final Membership asClient =
      new Membership(
          UUID.randomUUID(),
          UUID.randomUUID(),
          chris.id(),
          "client",
          "active",
          NOW,
          null,
          NOW,
          NOW);

  private final class FakeUsers implements UserRepository {
    User stored = chris;

    @Override
    public Optional<User> findBySubject(String subject) {
      return "sub-chris".equals(subject) ? Optional.of(stored) : Optional.empty();
    }

    @Override
    public List<Membership> membershipsOf(UUID userId) {
      return List.of(asClient);
    }

    @Override
    public boolean isPlatformAdmin(UUID userId) {
      return true;
    }

    @Override
    public java.util.Map<UUID, UUID> clientProfilesOf(UUID userId) {
      return java.util.Map.of(asClient.id(), UUID.randomUUID());
    }

    @Override
    public User save(User user) {
      stored = user;
      return user;
    }
  }

  private final FakeUsers users = new FakeUsers();

  @Test
  void theProfileHasTheUserTheirGymsAndTheAdminFlag() {
    var profile = new CurrentProfile(users).of("sub-chris");

    assertThat(profile.user()).isEqualTo(chris);
    assertThat(profile.memberships()).containsExactly(asClient);
    assertThat(profile.platformAdmin()).isTrue();
    assertThat(profile.clientIds()).containsKey(asClient.id());
  }

  @Test
  void anUnknownPersonIsRefused() {
    assertThatThrownBy(() -> new CurrentProfile(users).of("sub-nobody"))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(
            () ->
                new UpdateProfile(users, Clock.fixed(NOW, ZoneOffset.UTC))
                    .apply(
                        "sub-nobody",
                        new User.ProfileChange(
                            Change.keep(),
                            Change.keep(),
                            Change.keep(),
                            Change.keep(),
                            Change.keep())))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void updatingStoresTheChange() {
    User updated =
        new UpdateProfile(users, Clock.fixed(NOW.plusSeconds(5), ZoneOffset.UTC))
            .apply(
                "sub-chris",
                new User.ProfileChange(
                    Change.keep(),
                    Change.keep(),
                    Change.keep(),
                    Change.keep(),
                    Change.set("imperial")));

    assertThat(users.stored.displayUnits()).isEqualTo("imperial");
    assertThat(updated.updatedAt()).isEqualTo(NOW.plusSeconds(5));
  }
}
