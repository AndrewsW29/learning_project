package com.gym.compliance.infrastructure;

import com.gym.compliance.domain.AuditEntry;
import com.gym.compliance.domain.AuditLogRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Stores audit entries with plain JDBC; the table itself refuses updates and deletes. */
@ApplicationScoped
public class JdbcAuditLogRepository implements AuditLogRepository {

  private static final String INSERT =
      "insert into audit_log (gym_id, actor_user_id, actor_role, action, entity_table, client_id, reason, metadata) "
          + "values (?, ?, ?, ?, ?, ?, ?, ?::jsonb)";

  private final AgroalDataSource dataSource;
  private final ObjectMapper json;

  public JdbcAuditLogRepository(AgroalDataSource dataSource, ObjectMapper json) {
    this.dataSource = dataSource;
    this.json = json;
  }

  @Override
  public void append(AuditEntry entry) {
    try (Connection connection = dataSource.getConnection();
        PreparedStatement statement = connection.prepareStatement(INSERT)) {
      int position = 0;
      statement.setObject(++position, entry.gymId());
      statement.setObject(++position, entry.actorUserId());
      statement.setString(++position, entry.actorRole());
      statement.setString(++position, entry.action());
      statement.setString(++position, entry.entityTable());
      statement.setObject(++position, entry.clientId(), Types.OTHER);
      statement.setString(++position, entry.reason());
      statement.setString(++position, json.writeValueAsString(entry.metadata()));
      statement.executeUpdate();
    } catch (SQLException | JacksonException e) {
      throw new IllegalStateException("Could not write the audit log", e);
    }
  }
}
