package com.gym.identity.application;

import com.gym.identity.domain.Gym;
import com.gym.identity.domain.GymRepository;
import com.gym.shared.domain.DomainException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Creating, reading, changing and closing gyms. Who may do what is decided at the API. */
@ApplicationScoped
public class GymService {

  /** What a platform admin supplies to open a gym. */
  public record NewGym(
      String name,
      String slug,
      String timezone,
      String countryCode,
      String defaultUnits,
      Map<String, Object> settings,
      String firstAdminEmail) {}

  /** What may change; null fields stay as they are. */
  public record GymChange(
      String name,
      String timezone,
      String countryCode,
      String defaultUnits,
      Map<String, Object> settings) {}

  private final GymRepository gyms;
  private final Clock clock;

  @Inject
  public GymService(GymRepository gyms) {
    this(gyms, Clock.systemUTC());
  }

  GymService(GymRepository gyms, Clock clock) {
    this.gyms = gyms;
    this.clock = clock;
  }

  public Gym open(NewGym input) {
    Gym gym =
        Gym.open(
            input.name(),
            input.slug(),
            input.timezone(),
            input.countryCode(),
            input.defaultUnits(),
            input.settings(),
            clock.instant());
    gyms.open(gym, input.firstAdminEmail());
    return gym;
  }

  public List<Gym> list(String query, GymRepository.Cursor after, int limit) {
    return gyms.list(query == null || query.isBlank() ? null : query.strip(), after, limit);
  }

  public Gym get(UUID id) {
    return gyms.find(id).orElseThrow(GymService::missing);
  }

  public Gym update(UUID id, GymChange change) {
    Gym updated =
        get(id)
            .change(
                change.name(),
                change.timezone(),
                change.countryCode(),
                change.defaultUnits(),
                change.settings(),
                clock.instant());
    gyms.save(updated);
    return updated;
  }

  public void close(UUID id) {
    if (!gyms.softDelete(id, clock.instant())) {
      throw missing();
    }
  }

  private static DomainException missing() {
    return DomainException.notFound("Resource not found.");
  }
}
