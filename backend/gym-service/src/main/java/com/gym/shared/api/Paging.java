package com.gym.shared.api;

import com.gym.shared.domain.DomainException;
import com.gym.shared.infrastructure.CursorPage;

/**
 * The limit and cursor query parameters every list endpoint shares (see the Limit and Cursor
 * parameters in openapi.yaml).
 */
public final class Paging {

  public static final int DEFAULT_LIMIT = 25;
  public static final int MAX_LIMIT = 100;

  private Paging() {}

  public static int limit(Integer requested) {
    int limit = requested == null ? DEFAULT_LIMIT : requested;
    if (limit < 1 || limit > MAX_LIMIT) {
      throw DomainException.badRequest("The limit must be between 1 and " + MAX_LIMIT + ".");
    }
    return limit;
  }

  public static CursorPage.Cursor cursor(String value) {
    return value == null ? null : CursorPage.Cursor.decode(value);
  }
}
