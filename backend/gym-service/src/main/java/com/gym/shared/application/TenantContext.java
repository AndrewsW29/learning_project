package com.gym.shared.application;

import jakarta.enterprise.context.RequestScoped;
import java.util.Optional;
import java.util.UUID;

/** The gym the current request works in; read by the database layer for row-level security. */
@RequestScoped
public class TenantContext {

  private UUID gymId;

  public void use(UUID gym) {
    this.gymId = gym;
  }

  public Optional<UUID> gymId() {
    return Optional.ofNullable(gymId);
  }
}
