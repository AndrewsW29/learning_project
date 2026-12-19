package com.gym.client.infrastructure;

import com.gym.client.domain.StaffAssignment;
import com.gym.client.domain.StaffAssignmentRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JdbcStaffAssignmentRepository implements StaffAssignmentRepository {

  private static final String COLUMNS =
      "id, gym_id, client_id, staff_membership_id, assignment_role::text, starts_on, ends_on, created_at";

  private final AgroalDataSource dataSource;

  public JdbcStaffAssignmentRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Optional<String> activeRoleOf(UUID gymId, UUID staffMembershipId) {
    String sql =
        "select role::text from gym_memberships where id = ? and gym_id = ? and status = 'active'";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, staffMembershipId);
      s.setObject(2, gymId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(rs.getString(1)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the membership", e);
    }
  }

  @Override
  public boolean hasOpenAssignment(UUID clientId, UUID staffMembershipId, String role) {
    String sql =
        "select 1 from client_staff_assignments where client_id = ? and staff_membership_id = ? "
            + "and assignment_role = ?::gym_role and (ends_on is null or ends_on >= current_date)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setObject(++n, clientId);
      s.setObject(++n, staffMembershipId);
      s.setString(++n, role);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read assignments", e);
    }
  }

  @Override
  public void add(StaffAssignment a) {
    String sql =
        "insert into client_staff_assignments (id, gym_id, client_id, staff_membership_id, assignment_role, "
            + "starts_on, ends_on, created_at) values (?, ?, ?, ?, ?::gym_role, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setObject(++n, a.id());
      s.setObject(++n, a.gymId());
      s.setObject(++n, a.clientId());
      s.setObject(++n, a.staffMembershipId());
      s.setString(++n, a.assignmentRole());
      s.setDate(++n, Date.valueOf(a.startsOn()));
      s.setDate(++n, a.endsOn() == null ? null : Date.valueOf(a.endsOn()));
      s.setTimestamp(++n, Timestamp.from(a.createdAt()));
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not save the assignment", e);
    }
  }

  @Override
  public Optional<StaffAssignment> find(UUID clientId, UUID assignmentId) {
    String sql =
        "select " + COLUMNS + " from client_staff_assignments where id = ? and client_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, assignmentId);
      s.setObject(2, clientId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(read(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the assignment", e);
    }
  }

  @Override
  public void save(StaffAssignment a) {
    String sql = "update client_staff_assignments set ends_on = ? where id = ? and client_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setDate(++n, a.endsOn() == null ? null : Date.valueOf(a.endsOn()));
      s.setObject(++n, a.id());
      s.setObject(++n, a.clientId());
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not update the assignment", e);
    }
  }

  @Override
  public List<StaffAssignment> list(UUID clientId, Cursor after, int limit) {
    StringBuilder sql =
        new StringBuilder(
            "select " + COLUMNS + " from client_staff_assignments where client_id = ?");
    if (after != null) {
      sql.append(" and (created_at, id) < (?, ?)");
    }
    sql.append(" order by created_at desc, id desc limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql.toString())) {
      int n = 0;
      s.setObject(++n, clientId);
      if (after != null) {
        s.setTimestamp(++n, Timestamp.from(after.createdAt()));
        s.setObject(++n, after.id());
      }
      s.setInt(++n, limit);
      List<StaffAssignment> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(read(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read assignments", e);
    }
  }

  private static StaffAssignment read(ResultSet rs) throws SQLException {
    Date ends = rs.getDate("ends_on");
    LocalDate endsOn = ends == null ? null : ends.toLocalDate();
    return new StaffAssignment(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("client_id", UUID.class),
        rs.getObject("staff_membership_id", UUID.class),
        rs.getString("assignment_role"),
        rs.getDate("starts_on").toLocalDate(),
        endsOn,
        rs.getTimestamp("created_at").toInstant());
  }
}
