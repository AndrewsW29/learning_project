package com.gym.identity.infrastructure;

import com.gym.identity.domain.Member;
import com.gym.identity.domain.MemberRepository;
import com.gym.shared.domain.DomainException;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JdbcMemberRepository implements MemberRepository {

  private static final String UNIQUE_VIOLATION = "23505";
  private static final String SELECT =
      "select gm.id, gm.gym_id, gm.user_id, gm.role::text, gm.status::text, gm.joined_at, gm.ended_at, "
          + "gm.created_at, gm.updated_at, u.email, u.full_name, u.preferred_name, u.phone "
          + "from gym_memberships gm join users u on u.id = gm.user_id where gm.gym_id = ?";

  private final AgroalDataSource dataSource;

  public JdbcMemberRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Member invite(UUID gymId, String email, String fullName, String role) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement("select invite_member(?, ?, ?, ?::gym_role)")) {
      int n = 0;
      s.setObject(++n, gymId);
      s.setString(++n, email);
      s.setString(++n, fullName);
      s.setString(++n, role);
      UUID id;
      try (ResultSet rs = s.executeQuery()) {
        rs.next();
        id = rs.getObject(1, UUID.class);
      }
      return find(gymId, id)
          .orElseThrow(() -> new IllegalStateException("The invitation vanished"));
    } catch (SQLException e) {
      if (UNIQUE_VIOLATION.equals(e.getSQLState())) {
        throw DomainException.conflict(
            "That person is already a member of this gym. Edit the member instead.");
      }
      throw new IllegalStateException("Could not invite the member", e);
    }
  }

  @Override
  public List<Member> list(UUID gymId, String role, String status, Cursor after, int limit) {
    StringBuilder sql = new StringBuilder(SELECT);
    if (role != null) {
      sql.append(" and gm.role = ?::gym_role");
    }
    if (status != null) {
      sql.append(" and gm.status = ?::membership_status");
    }
    if (after != null) {
      sql.append(" and (gm.created_at, gm.id) < (?, ?)");
    }
    sql.append(" order by gm.created_at desc, gm.id desc limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql.toString())) {
      int n = 0;
      s.setObject(++n, gymId);
      if (role != null) {
        s.setString(++n, role);
      }
      if (status != null) {
        s.setString(++n, status);
      }
      if (after != null) {
        s.setTimestamp(++n, Timestamp.from(after.createdAt()));
        s.setObject(++n, after.id());
      }
      s.setInt(++n, limit);
      List<Member> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(read(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read members", e);
    }
  }

  @Override
  public Optional<Member> find(UUID gymId, UUID membershipId) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(SELECT + " and gm.id = ?")) {
      s.setObject(1, gymId);
      s.setObject(2, membershipId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(read(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the member", e);
    }
  }

  @Override
  public void save(Member m) {
    String sql =
        "update gym_memberships set role = ?::gym_role, status = ?::membership_status, ended_at = ?, "
            + "updated_at = ? where id = ? and gym_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setString(++n, m.role());
      s.setString(++n, m.status());
      s.setTimestamp(++n, m.endedAt() == null ? null : Timestamp.from(m.endedAt()));
      s.setTimestamp(++n, Timestamp.from(m.updatedAt()));
      s.setObject(++n, m.id());
      s.setObject(++n, m.gymId());
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not update the member", e);
    }
  }

  private static Member read(ResultSet rs) throws SQLException {
    return new Member(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("user_id", UUID.class),
        rs.getString("role"),
        rs.getString("status"),
        instant(rs.getTimestamp("joined_at")),
        instant(rs.getTimestamp("ended_at")),
        instant(rs.getTimestamp("created_at")),
        instant(rs.getTimestamp("updated_at")),
        rs.getString("email"),
        rs.getString("full_name"),
        rs.getString("preferred_name"),
        rs.getString("phone"));
  }

  private static Instant instant(Timestamp value) {
    return value == null ? null : value.toInstant();
  }
}
