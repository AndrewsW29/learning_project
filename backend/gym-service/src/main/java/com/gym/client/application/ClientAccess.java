package com.gym.client.application;

import java.util.UUID;

/**
 * Who may touch a client's data in this gym: a gym admin, the client themself, or a trainer or
 * nutritionist who is assigned to them. Anyone else gets "not found", never "forbidden".
 */
public interface ClientAccess {

  /** What the caller is, for this client. [actorRole] goes into the audit log. */
  record Grant(String actorRole, boolean self) {}

  Grant require(UUID clientId, UUID userId);
}
