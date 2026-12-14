package com.gym.compliance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.compliance.application.AuditLogger;
import com.gym.compliance.domain.AuditEntry;
import com.gym.shared.domain.Roles;
import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class AuditLoggerTest {

  @Inject AuditLogger logger;
  @Inject AgroalDataSource dataSource;

  private UUID newGym() throws SQLException {
    UUID gym = UUID.randomUUID();
    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement()) {
      s.execute(
          "insert into gyms (id, name, slug, timezone, country_code) values ('"
              + gym
              + "', 'Audit gym', 'audit-"
              + gym
              + "', 'UTC', 'US')");
    }
    return gym;
  }

  @Test
  void recordsAnEntryWithItsDetails() throws SQLException {
    UUID gym = newGym();
    UUID client = UUID.randomUUID();
    logger.record(
        AuditEntry.of(
                gym,
                null,
                Roles.PLATFORM_ADMIN,
                "support_access",
                "client_profiles",
                client,
                "Ticket 4411")
            .with(Map.of("path", "/clients")));

    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement();
        ResultSet rows =
            s.executeQuery(
                "select action, reason, client_id::text, metadata->>'path' from audit_log where gym_id = '"
                    + gym
                    + "'")) {
      assertThat(rows.next()).isTrue();
      assertThat(rows.getString(1)).isEqualTo("support_access");
      assertThat(rows.getString(2)).isEqualTo("Ticket 4411");
      assertThat(rows.getString(3)).isEqualTo(client.toString());
      assertThat(rows.getString(4)).isEqualTo("/clients");
    }
  }

  @Test
  void entriesCannotBeChangedOrRemoved() throws SQLException {
    UUID gym = newGym();
    logger.record(
        AuditEntry.of(gym, null, Roles.TRAINER, "client.read", "client_profiles", null, null));

    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement()) {
      assertThatThrownBy(
              () -> s.execute("update audit_log set action = 'x' where gym_id = '" + gym + "'"))
          .hasMessageContaining("append-only");
      assertThatThrownBy(() -> s.execute("delete from audit_log where gym_id = '" + gym + "'"))
          .hasMessageContaining("append-only");
    }
  }
}
