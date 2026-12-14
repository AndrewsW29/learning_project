package com.gym.shared.application;

import java.time.Duration;

/** Port for private file storage. Files never pass through this service: clients use the links. */
public interface ObjectStorage {

  SignedLink uploadLink(String key, Duration lifetime);

  SignedLink viewLink(String key, Duration lifetime);
}
