package com.gym.training.application;

import java.util.Set;
import java.util.UUID;

/** Port: which body regions a client cannot load right now. */
public interface ClientSafety {

  /** Throws not-found when the caller has no access to the client. */
  Set<String> activeInjuryRegions(UUID gymId, UUID clientId, UUID callerId);
}
