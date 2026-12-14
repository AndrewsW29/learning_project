package com.gym.compliance.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.gym.compliance.domain.AuditEntry;
import com.gym.compliance.domain.AuditLogRepository;
import com.gym.shared.domain.Roles;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditLoggerUnitTest {

  static class InMemoryAuditLog implements AuditLogRepository {
    final List<AuditEntry> entries = new ArrayList<>();

    @Override
    public void append(AuditEntry entry) {
      entries.add(entry);
    }
  }

  @Test
  void recordPassesTheEntryToTheStore() {
    var store = new InMemoryAuditLog();
    var logger = new AuditLogger(store);
    var entry =
        AuditEntry.of(
            UUID.randomUUID(),
            UUID.randomUUID(),
            Roles.TRAINER,
            "client.read",
            "client_profiles",
            null,
            null);

    logger.record(entry);

    assertThat(store.entries).containsExactly(entry);
  }
}
