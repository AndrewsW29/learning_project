package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.logging.Level;
import java.util.logging.LogRecord;
import org.junit.jupiter.api.Test;

class RedactingLogFilterTest {

  private final RedactingLogFilter filter = new RedactingLogFilter();

  @Test
  void masksPersonalAndHealthValuesAndKeepsTheRecord() {
    var record = new LogRecord(Level.INFO, "saved check-in for ana@example.com weight=84.7");

    boolean kept = filter.isLoggable(record);

    assertThat(kept).isTrue();
    assertThat(record.getMessage()).doesNotContain("ana@example.com").doesNotContain("84.7");
  }

  @Test
  void masksValuesPassedAsParameters() {
    var record = new LogRecord(Level.INFO, "client {0} height={1}");
    record.setParameters(new Object[] {"ana@example.com", 178});

    filter.isLoggable(record);

    assertThat(record.getMessage()).doesNotContain("ana@example.com").doesNotContain("178");
    assertThat(record.getParameters()).isNull();
  }

  @Test
  void leavesHarmlessMessagesAlone() {
    var record = new LogRecord(Level.INFO, "session started");

    filter.isLoggable(record);

    assertThat(record.getMessage()).isEqualTo("session started");
  }
}
