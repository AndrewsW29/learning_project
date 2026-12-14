package com.gym.support;

import io.smallrye.jwt.build.Jwt;
import java.util.List;
import java.util.Set;

/** Builds signed tokens for tests (signed with the test-only key in src/test/resources). */
public final class TestTokens {

  public static final String ISSUER = "https://test.gym/issuer";

  private TestTokens() {}

  public static String forUser(String subject, Set<String> roles, List<String> gymIds) {
    return Jwt.issuer(ISSUER)
        .subject(subject)
        .groups(roles)
        .claim("gym_ids", gymIds)
        .expiresIn(3600)
        .sign();
  }
}
