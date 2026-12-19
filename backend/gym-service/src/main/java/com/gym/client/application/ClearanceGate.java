package com.gym.client.application;

import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.UUID;

/**
 * Asks whether a client may start a program or a session. A flagged screening that nobody has
 * cleared blocks both; the newest screening decides.
 */
@ApplicationScoped
public class ClearanceGate {

  private final ScreeningRepository screenings;

  public ClearanceGate(ScreeningRepository screenings) {
    this.screenings = screenings;
  }

  public boolean isBlocked(UUID clientId) {
    return screenings.latest(clientId).map(Screening::blocksTraining).orElse(false);
  }
}
