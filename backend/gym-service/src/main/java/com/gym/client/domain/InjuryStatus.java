package com.gym.client.domain;

import com.gym.shared.domain.DomainException;
import java.util.Locale;

public enum InjuryStatus {
  ACTIVE,
  RECOVERING,
  RESOLVED;

  public String code() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static InjuryStatus fromCode(String code) {
    try {
      return valueOf(code.trim().toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw DomainException.unprocessable("Unknown injury status: " + code + ".");
    }
  }
}
