package com.gym.training.application;

import java.util.UUID;

/** Port to the client context: who may work with a client, and whether the client may train yet. */
public interface ClientPort {

  /**
   * Throws not-found when the caller has no access to the client. Returns true when the caller is
   * the client.
   */
  boolean requireAccess(UUID clientId, UUID callerId);

  /**
   * Like [requireAccess], and when staff (not the client) read the client's data the read is
   * written to the audit log under [action].
   */
  boolean requireAccessAudited(UUID gymId, UUID clientId, UUID callerId, String action);

  /** Whether a flagged health screening is still waiting for clearance. */
  boolean clearanceMissing(UUID clientId);
}
