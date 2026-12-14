package com.gym.compliance.domain;

import java.util.List;
import java.util.UUID;

public interface DeviceTokenRepository {

  List<DeviceToken> tokensOf(UUID userId);

  /** Stores the phone for this person. Returns true when it was new, false on a replay. */
  boolean register(UUID userId, UUID tokenId, String platform, String token);
}
