package com.gym.shared.infrastructure;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

/** Cursor paging as defined in the API contract: newest first, opaque cursor. */
public record CursorPage<T>(List<T> data, Pagination pagination) {

  /** Paging block of a list response. */
  public record Pagination(String nextCursor, boolean hasMore) {}

  /** Position after which the next page starts. */
  public record Cursor(Instant createdAt, UUID id) {

    public String encode() {
      String raw = createdAt.toString() + "|" + id;
      return Base64.getUrlEncoder()
          .withoutPadding()
          .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    public static Cursor decode(String value) {
      try {
        String raw = new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
        String[] parts = raw.split("\\|", 2);
        return new Cursor(Instant.parse(parts[0]), UUID.fromString(parts[1]));
      } catch (RuntimeException e) {
        throw com.gym.shared.domain.DomainException.badRequest("The cursor is not valid.");
      }
    }
  }

  public static <T> CursorPage<T> of(
      List<T> fetchedOneExtra, int limit, java.util.function.Function<T, Cursor> cursorOf) {
    boolean hasMore = fetchedOneExtra.size() > limit;
    List<T> data = hasMore ? fetchedOneExtra.subList(0, limit) : fetchedOneExtra;
    String next = hasMore ? cursorOf.apply(data.get(data.size() - 1)).encode() : null;
    return new CursorPage<>(data, new Pagination(next, hasMore));
  }
}
