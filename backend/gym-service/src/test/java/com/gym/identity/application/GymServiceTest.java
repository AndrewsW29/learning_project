package com.gym.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.identity.domain.Gym;
import com.gym.identity.domain.GymRepository;
import com.gym.shared.domain.DomainException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GymServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  /** Keeps gyms in memory; a repeated slug is a conflict, like the database. */
  private static final class InMemoryGyms implements GymRepository {
    final Map<UUID, Gym> byId = new java.util.LinkedHashMap<>();
    final List<String> invited = new ArrayList<>();

    @Override
    public void open(Gym gym, String firstAdminEmail) {
      if (byId.values().stream().anyMatch(g -> g.slug().equals(gym.slug()))) {
        throw DomainException.conflict("That slug is already taken.");
      }
      byId.put(gym.id(), gym);
      invited.add(firstAdminEmail);
    }

    @Override
    public List<Gym> list(String query, Cursor after, int limit) {
      return byId.values().stream()
          .filter(g -> query == null || g.name().contains(query))
          .limit(limit)
          .toList();
    }

    @Override
    public Optional<Gym> find(UUID id) {
      return Optional.ofNullable(byId.get(id));
    }

    @Override
    public void save(Gym gym) {
      byId.put(gym.id(), gym);
    }

    @Override
    public boolean softDelete(UUID id, Instant when) {
      return byId.remove(id) != null;
    }
  }

  private final InMemoryGyms repository = new InMemoryGyms();
  private final GymService service = new GymService(repository, Clock.fixed(NOW, ZoneOffset.UTC));

  private GymService.NewGym request(String slug) {
    return new GymService.NewGym(
        "Iron Works", slug, "UTC", "US", "metric", Map.of(), "ana@example.com");
  }

  @Test
  void openingAGymInvitesItsFirstAdmin() {
    Gym gym = service.open(request("iron"));

    assertThat(service.get(gym.id()).slug()).isEqualTo("iron");
    assertThat(repository.invited).containsExactly("ana@example.com");
    assertThat(gym.createdAt()).isEqualTo(NOW);
  }

  @Test
  void aSecondGymWithTheSameSlugIsAConflict() {
    service.open(request("iron"));

    assertThatThrownBy(() -> service.open(request("iron")))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.CONFLICT));
  }

  @Test
  void listIgnoresABlankQuery() {
    service.open(request("iron"));

    assertThat(service.list("  ", null, 10)).hasSize(1);
    assertThat(service.list("Nope", null, 10)).isEmpty();
  }

  @Test
  void updatingChangesTheStoredGym() {
    Gym gym = service.open(request("iron"));

    Gym updated =
        service.update(gym.id(), new GymService.GymChange("Renamed", null, null, null, null));

    assertThat(updated.name()).isEqualTo("Renamed");
    assertThat(service.get(gym.id()).name()).isEqualTo("Renamed");
  }

  @Test
  void aMissingGymIsNotFound() {
    UUID unknown = UUID.randomUUID();

    assertThatThrownBy(() -> service.get(unknown)).isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> service.close(unknown)).isInstanceOf(DomainException.class);
  }

  @Test
  void closingRemovesTheGym() {
    Gym gym = service.open(request("iron"));

    service.close(gym.id());

    assertThatThrownBy(() -> service.get(gym.id())).isInstanceOf(DomainException.class);
  }
}
