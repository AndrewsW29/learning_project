package com.gym.compliance.infrastructure;

import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationKind;
import com.gym.compliance.domain.NotificationRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JdbcNotificationRepository implements NotificationRepository {

  private static final String COLUMNS =
      "id, gym_id, user_id, kind, title, body, related_type, related_id, created_at, read_at";

  private final AgroalDataSource dataSource;

  public JdbcNotificationRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public void append(Notification n) {
    String sql =
        "insert into notifications (id, gym_id, user_id, kind, title, body, related_type, related_id, created_at) "
            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int i = 0;
      s.setObject(++i, n.id());
      s.setObject(++i, n.gymId());
      s.setObject(++i, n.userId());
      s.setString(++i, n.kind().code());
      s.setString(++i, n.title());
      s.setString(++i, n.body());
      s.setString(++i, n.relatedType());
      s.setObject(++i, n.relatedId(), Types.OTHER);
      s.setTimestamp(++i, Timestamp.from(n.createdAt()));
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not save the notification", e);
    }
  }

  @Override
  public List<Notification> list(UUID userId, boolean unreadOnly, Cursor after, int limit) {
    StringBuilder sql =
        new StringBuilder("select " + COLUMNS + " from notifications where user_id = ?");
    if (unreadOnly) {
      sql.append(" and read_at is null");
    }
    if (after != null) {
      sql.append(" and (created_at, id) < (?, ?)");
    }
    sql.append(" order by created_at desc, id desc limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql.toString())) {
      int i = 0;
      s.setObject(++i, userId);
      if (after != null) {
        s.setTimestamp(++i, Timestamp.from(after.createdAt()));
        s.setObject(++i, after.id());
      }
      s.setInt(++i, limit);
      List<Notification> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(read(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read notifications", e);
    }
  }

  @Override
  public Optional<Notification> markRead(UUID userId, UUID id) {
    String sql =
        "update notifications set read_at = coalesce(read_at, now()) where id = ? and user_id = ? returning "
            + COLUMNS;
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, id);
      s.setObject(2, userId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(read(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not mark the notification read", e);
    }
  }

  private static Notification read(ResultSet rs) throws SQLException {
    Timestamp readAt = rs.getTimestamp("read_at");
    return new Notification(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("user_id", UUID.class),
        NotificationKind.fromCode(rs.getString("kind")),
        rs.getString("title"),
        rs.getString("body"),
        rs.getString("related_type"),
        rs.getObject("related_id", UUID.class),
        rs.getTimestamp("created_at").toInstant(),
        readAt == null ? null : readAt.toInstant());
  }
}
