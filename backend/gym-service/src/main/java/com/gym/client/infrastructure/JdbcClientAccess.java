package com.gym.client.infrastructure;

import com.gym.client.application.ClientAccess;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Decides from the memberships table, not from the token: the same person can be a trainer in one
 * gym and a client in another.
 */
@ApplicationScoped
public class JdbcClientAccess implements ClientAccess {

  private static final String CLIENT_ROW =
      "select cp.gym_id, m.user_id from client_profiles cp join gym_memberships m on m.id = cp.membership_id "
          + "where cp.id = ? and cp.deleted_at is null";
  private static final String MY_ROLES =
      "select role::text from gym_memberships where gym_id = ? and user_id = ? and status = 'active'";
  private static final String MY_ASSIGNMENT =
      "select a.assignment_role::text from client_staff_assignments a "
          + "join gym_memberships sm on sm.id = a.staff_membership_id "
          + "where a.client_id = ? and sm.user_id = ? and sm.status = 'active' "
          + "and a.starts_on <= current_date and (a.ends_on is null or a.ends_on >= current_date) limit 1";

  private final AgroalDataSource dataSource;

  public JdbcClientAccess(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Grant require(UUID clientId, UUID userId) {
    try (Connection c = dataSource.getConnection()) {
      UUID gym = null;
      UUID owner = null;
      try (PreparedStatement s = c.prepareStatement(CLIENT_ROW)) {
        s.setObject(1, clientId);
        try (ResultSet rs = s.executeQuery()) {
          if (rs.next()) {
            gym = rs.getObject(1, UUID.class);
            owner = rs.getObject(2, UUID.class);
          }
        }
      }
      if (gym == null) {
        throw notFound();
      }
      Set<String> roles = rolesIn(c, gym, userId);
      if (roles.contains(Roles.GYM_ADMIN)) {
        return new Grant(Roles.GYM_ADMIN, false);
      }
      if (roles.contains(Roles.CLIENT) && userId.equals(owner)) {
        return new Grant(Roles.CLIENT, true);
      }
      String assigned = assignmentRole(c, clientId, userId);
      if (assigned != null) {
        return new Grant(assigned, false);
      }
      throw notFound();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not check access to the client", e);
    }
  }

  private static Set<String> rolesIn(Connection c, UUID gym, UUID userId) throws SQLException {
    Set<String> roles = new HashSet<>();
    try (PreparedStatement s = c.prepareStatement(MY_ROLES)) {
      s.setObject(1, gym);
      s.setObject(2, userId);
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          roles.add(rs.getString(1));
        }
      }
    }
    return roles;
  }

  private static String assignmentRole(Connection c, UUID clientId, UUID userId)
      throws SQLException {
    try (PreparedStatement s = c.prepareStatement(MY_ASSIGNMENT)) {
      s.setObject(1, clientId);
      s.setObject(2, userId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? rs.getString(1) : null;
      }
    }
  }

  private static DomainException notFound() {
    return DomainException.notFound("Resource not found.");
  }
}
