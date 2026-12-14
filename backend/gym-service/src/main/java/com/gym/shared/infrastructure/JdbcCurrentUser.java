package com.gym.shared.infrastructure;

import com.gym.shared.application.CurrentUser;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

@ApplicationScoped
public class JdbcCurrentUser implements CurrentUser {

  private final AgroalDataSource dataSource;

  public JdbcCurrentUser(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public UUID idFor(String subject) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement("select user_id_for_subject(?)")) {
      s.setString(1, subject);
      try (ResultSet rs = s.executeQuery()) {
        UUID id = rs.next() ? rs.getObject(1, UUID.class) : null;
        if (id == null) {
          throw CurrentUser.unknown();
        }
        return id;
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not look up the user", e);
    }
  }
}
