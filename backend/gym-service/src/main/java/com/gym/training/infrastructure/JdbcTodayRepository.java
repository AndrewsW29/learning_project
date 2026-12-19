package com.gym.training.infrastructure;

import com.gym.training.domain.TodayRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JdbcTodayRepository implements TodayRepository {

  private final AgroalDataSource dataSource;

  public JdbcTodayRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Optional<UUID> activeProgramId(UUID clientId) {
    return queryId(
        "select id from programs where client_id = ? and status = 'active' order by updated_at desc, id desc limit 1",
        clientId,
        null);
  }

  @Override
  public Optional<UUID> lastLoggedDay(UUID clientId, UUID programId) {
    return queryId(
        "select s.program_day_id from workout_sessions s join program_days d on d.id = s.program_day_id "
            + "where s.client_id = ? and d.program_id = ? order by s.started_at desc, s.created_at desc limit 1",
        clientId,
        programId);
  }

  @Override
  public int workoutsSince(UUID clientId, Instant since) {
    String sql = "select count(*) from workout_sessions where client_id = ? and started_at >= ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, clientId);
      s.setTimestamp(2, Timestamp.from(since));
      try (ResultSet rs = s.executeQuery()) {
        rs.next();
        return rs.getInt(1);
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not count workouts", e);
    }
  }

  private Optional<UUID> queryId(String sql, UUID first, UUID second) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, first);
      if (second != null) {
        s.setObject(2, second);
      }
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.ofNullable(rs.getObject(1, UUID.class)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the plan", e);
    }
  }
}
