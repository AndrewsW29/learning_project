package com.gym.client.infrastructure;

import com.gym.client.application.ClientDirectory;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class JdbcClientDirectory implements ClientDirectory {

  private final AgroalDataSource dataSource;

  public JdbcClientDirectory(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public List<UUID> assignedStaffUserIds(UUID clientId) {
    String sql =
        "select distinct sm.user_id from client_staff_assignments a "
            + "join gym_memberships sm on sm.id = a.staff_membership_id "
            + "where a.client_id = ? and sm.status = 'active' "
            + "and a.starts_on <= current_date and (a.ends_on is null or a.ends_on >= current_date)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, clientId);
      List<UUID> users = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          users.add(rs.getObject(1, UUID.class));
        }
      }
      return users;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the client's staff", e);
    }
  }

  @Override
  public String displayName(UUID clientId) {
    String sql =
        "select coalesce(u.preferred_name, u.full_name) from client_profiles cp "
            + "join gym_memberships m on m.id = cp.membership_id join users u on u.id = m.user_id where cp.id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, clientId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? rs.getString(1) : "A client";
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the client's name", e);
    }
  }
}
