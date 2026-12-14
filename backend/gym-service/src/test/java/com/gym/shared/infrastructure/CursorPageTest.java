package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CursorPageTest {

  record Row(Instant at, UUID id) {}

  @Test
  void cursorRoundTrips() {
    var cursor = new CursorPage.Cursor(Instant.parse("2026-12-12T10:00:00Z"), UUID.randomUUID());

    assertThat(CursorPage.Cursor.decode(cursor.encode())).isEqualTo(cursor);
  }

  @Test
  void badCursorIsABadRequest() {
    assertThatThrownBy(() -> CursorPage.Cursor.decode("not-a-cursor"))
        .isInstanceOf(DomainException.class)
        .extracting(e -> ((DomainException) e).kind())
        .isEqualTo(DomainException.Kind.BAD_REQUEST);
  }

  @Test
  void extraRowMeansMorePagesAndGivesTheNextCursor() {
    var rows = List.of(row(3), row(2), row(1));

    var page = CursorPage.of(rows, 2, r -> new CursorPage.Cursor(r.at(), r.id()));

    assertThat(page.data()).hasSize(2);
    assertThat(page.pagination().hasMore()).isTrue();
    assertThat(page.pagination().nextCursor()).isNotNull();
  }

  @Test
  void lastPageHasNoCursor() {
    var page = CursorPage.of(List.of(row(1)), 2, r -> new CursorPage.Cursor(r.at(), r.id()));

    assertThat(page.pagination().hasMore()).isFalse();
    assertThat(page.pagination().nextCursor()).isNull();
  }

  private static Row row(int day) {
    return new Row(Instant.parse("2026-12-0" + day + "T10:00:00Z"), UUID.randomUUID());
  }
}
