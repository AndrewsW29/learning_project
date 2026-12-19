package com.gym.training.infrastructure;

import com.gym.client.application.InjuryRegions;
import com.gym.training.application.ClientSafety;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;
import java.util.UUID;

/** Asks the client context which areas are injured; training never reads client tables itself. */
@ApplicationScoped
public class ClientSafetyAdapter implements ClientSafety {

  private final InjuryRegions injuries;

  public ClientSafetyAdapter(InjuryRegions injuries) {
    this.injuries = injuries;
  }

  @Override
  public Set<String> activeInjuryRegions(UUID gymId, UUID clientId, UUID callerId) {
    return injuries.activeFor(gymId, clientId, callerId);
  }
}
