package com.gym.client.application;

import java.util.List;
import java.util.UUID;

/** Read-only lookups about a client that other use cases need. */
public interface ClientDirectory {

  /** Users of the trainers and nutritionists currently assigned to this client. */
  List<UUID> assignedStaffUserIds(UUID clientId);

  String displayName(UUID clientId);
}
