package com.gym.identity.infrastructure;

import com.gym.identity.domain.Membership;
import com.gym.identity.domain.User;
import com.gym.identity.domain.UserRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Reads and writes through the me_* database functions, because /me spans gyms. */
@ApplicationScoped
public class JdbcUserRepository implements UserRepository {

  private static final String USER_COLUMNS =
      "id, email, full_name, preferred_name, phone, locale, display_units, created_at, updated_at";
  private static final String MEMBERSHIP_COLUMNS =
      "id, gym_id, user_id, role::text, status::text, joined_at, ended_at, created_at, updated_at";

  private final AgroalDataSource dataSource;

  public JdbcUserRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Optional<User> findBySubject(String subject) {
    String sql = "select " + USER_COLUMNS + " from me_user(?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setString(1, subject);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(readUser(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the user", e);
    }
  }

  @Override
  public List<Membership> membershipsOf(UUID userId) {
    String sql = "select " + MEMBERSHIP_COLUMNS + " from me_memberships(?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, userId);
      List<Membership> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(readMembership(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read memberships", e);
    }
  }

  @Override
  public boolean isPlatformAdmin(UUID userId) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement("select me_is_platform_admin(?)")) {
      s.setObject(1, userId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() && rs.getBoolean(1);
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not check platform access", e);
    }
  }

  @Override
  public Map<UUID, UUID> clientProfilesOf(UUID userId) {
    String sql = "select membership_id, client_id from me_client_profiles(?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, userId);
      Map<UUID, UUID> byMembership = new HashMap<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          byMembership.put(
              rs.getObject("membership_id", UUID.class), rs.getObject("client_id", UUID.class));
        }
      }
      return byMembership;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read client profiles", e);
    }
  }

  @Override
  public User save(User user) {
    String sql = "select " + USER_COLUMNS + " from me_update(?, ?, ?, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setObject(++n, user.id());
      s.setString(++n, user.fullName());
      s.setString(++n, user.preferredName());
      s.setString(++n, user.phone());
      s.setString(++n, user.locale());
      s.setString(++n, user.displayUnits());
      try (ResultSet rs = s.executeQuery()) {
        if (!rs.next()) {
          throw new IllegalStateException("The user to update was not found");
        }
        return readUser(rs);
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not update the user", e);
    }
  }

  private static User readUser(ResultSet rs) throws SQLException {
    return new User(
        rs.getObject("id", UUID.class),
        rs.getString("email"),
        rs.getString("full_name"),
        rs.getString("preferred_name"),
        rs.getString("phone"),
        rs.getString("locale"),
        rs.getString("display_units"),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant());
  }

  private static Membership readMembership(ResultSet rs) throws SQLException {
    return new Membership(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("user_id", UUID.class),
        rs.getString("role"),
        rs.getString("status"),
        instant(rs.getTimestamp("joined_at")),
        instant(rs.getTimestamp("ended_at")),
        instant(rs.getTimestamp("created_at")),
        instant(rs.getTimestamp("updated_at")));
  }

  private static Instant instant(Timestamp value) {
    return value == null ? null : value.toInstant();
  }
}
