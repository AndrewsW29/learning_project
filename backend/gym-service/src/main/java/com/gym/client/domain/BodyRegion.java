package com.gym.client.domain;

import com.gym.shared.domain.DomainException;
import java.util.Locale;

/** Where an injury is. Codes match the body_region type in the database. */
public enum BodyRegion {
  NECK,
  SHOULDER,
  ELBOW,
  WRIST,
  CHEST,
  UPPER_BACK,
  LOWER_BACK,
  CORE,
  HIP,
  KNEE,
  ANKLE;

  public String code() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static BodyRegion fromCode(String code) {
    if (code == null || code.isBlank()) {
      throw DomainException.unprocessable("A body part is required.");
    }
    try {
      return valueOf(code.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw DomainException.unprocessable("Unknown body part: " + code + ".");
    }
  }
}
