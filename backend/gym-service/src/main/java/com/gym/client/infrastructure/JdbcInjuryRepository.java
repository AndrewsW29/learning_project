package com.gym.client.infrastructure;

import com.gym.client.domain.BodyRegion;
import com.gym.client.domain.Injury;
import com.gym.client.domain.InjuryRepository;
import com.gym.client.domain.InjuryStatus;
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
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@ApplicationScoped
public class JdbcInjuryRepository implements InjuryRepository {

  private static final String COLUMNS =
      "id, gym_id, client_id, body_region::text, side, status::text, notes, started_on, resolved_on, created_at, updated_at";

  private final AgroalDataSource dataSource;

  public JdbcInjuryRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public void add(Injury i) {
    String sql =
        "insert into client_injuries (id, gym_id, client_id, body_region, side, status, notes, started_on, resolved_on, "
            + "created_at, updated_at) values (?, ?, ?, ?::body_region, ?, ?::injury_status, ?, ?, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      bind(s, i);
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not save the injury", e);
    }
  }

  @Override
  public void save(Injury i) {
    String sql =
        "update client_injuries set side = ?, status = ?::injury_status, notes = ?, started_on = ?, resolved_on = ?, "
            + "updated_at = ? where id = ? and client_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setString(++n, i.side());
      s.setString(++n, i.status().code());
      s.setString(++n, i.notes());
      s.setObject(++n, i.startedOn() == null ? null : Date.valueOf(i.startedOn()));
      s.setObject(++n, i.resolvedOn() == null ? null : Date.valueOf(i.resolvedOn()));
      s.setTimestamp(++n, Timestamp.from(i.updatedAt()));
      s.setObject(++n, i.id());
      s.setObject(++n, i.clientId());
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not update the injury", e);
    }
  }

  @Override
  public List<Injury> list(UUID clientId, Cursor after, int limit) {
    StringBuilder sql =
        new StringBuilder("select " + COLUMNS + " from client_injuries where client_id = ?");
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
      List<Injury> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(read(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read injuries", e);
    }
  }

  @Override
  public Optional<Injury> find(UUID clientId, UUID injuryId) {
    String sql = "select " + COLUMNS + " from client_injuries where id = ? and client_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, injuryId);
      s.setObject(2, clientId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(read(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the injury", e);
    }
  }

  @Override
  public Set<String> activeRegions(UUID clientId) {
    String sql =
        "select distinct body_region::text from client_injuries where client_id = ? and status <> 'resolved'";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, clientId);
      Set<String> regions = new HashSet<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          regions.add(rs.getString(1));
        }
      }
      return regions;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read injuries", e);
    }
  }

  private static void bind(PreparedStatement s, Injury i) throws SQLException {
    int n = 0;
    s.setObject(++n, i.id());
    s.setObject(++n, i.gymId());
    s.setObject(++n, i.clientId());
    s.setString(++n, i.region().code());
    s.setString(++n, i.side());
    s.setString(++n, i.status().code());
    s.setString(++n, i.notes());
    s.setObject(++n, i.startedOn() == null ? null : Date.valueOf(i.startedOn()));
    s.setObject(++n, i.resolvedOn() == null ? null : Date.valueOf(i.resolvedOn()));
    s.setTimestamp(++n, Timestamp.from(i.createdAt()));
    s.setTimestamp(++n, Timestamp.from(i.updatedAt()));
  }

  private static Injury read(ResultSet rs) throws SQLException {
    return new Injury(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("client_id", UUID.class),
        BodyRegion.fromCode(rs.getString("body_region")),
        rs.getString("side"),
        InjuryStatus.fromCode(rs.getString("status")),
        rs.getString("notes"),
        date(rs.getDate("started_on")),
        date(rs.getDate("resolved_on")),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant());
  }

  private static LocalDate date(Date value) {
    return value == null ? null : value.toLocalDate();
  }
}
