package com.gym.identity.infrastructure;

import com.gym.identity.domain.Gym;
import com.gym.identity.domain.GymRepository;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@ApplicationScoped
public class JdbcGymRepository implements GymRepository {

  private static final String UNIQUE_VIOLATION = "23505";
  private static final TypeReference<Map<String, Object>> SETTINGS = new TypeReference<>() {};
  private static final String COLUMNS =
      "id, name, slug, timezone, country_code, default_units, settings::text, created_at, updated_at";

  private final AgroalDataSource dataSource;
  private final ObjectMapper json;

  public JdbcGymRepository(AgroalDataSource dataSource, ObjectMapper json) {
    this.dataSource = dataSource;
    this.json = json;
  }

  @Override
  public void open(Gym g, String firstAdminEmail) {
    String sql = "select platform_create_gym(?, ?, ?, ?, ?, ?, ?::jsonb, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setObject(++n, g.id());
      s.setString(++n, g.name());
      s.setString(++n, g.slug());
      s.setString(++n, g.timezone());
      s.setString(++n, g.countryCode());
      s.setString(++n, g.defaultUnits());
      s.setString(++n, write(g.settings()));
      s.setString(++n, firstAdminEmail);
      s.execute();
    } catch (SQLException e) {
      if (UNIQUE_VIOLATION.equals(e.getSQLState())) {
        throw DomainException.conflict("That slug is already taken.");
      }
      throw new IllegalStateException("Could not create the gym", e);
    }
  }

  @Override
  public List<Gym> list(String query, Cursor after, int limit) {
    String sql = "select " + COLUMNS + " from platform_list_gyms(?, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setString(++n, query);
      s.setTimestamp(++n, after == null ? null : Timestamp.from(after.createdAt()));
      s.setObject(++n, after == null ? null : after.id());
      s.setInt(++n, limit);
      List<Gym> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(read(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read gyms", e);
    }
  }

  @Override
  public Optional<Gym> find(UUID id) {
    String sql = "select " + COLUMNS + " from gyms where id = ? and deleted_at is null";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, id);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? Optional.of(read(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the gym", e);
    }
  }

  @Override
  public void save(Gym g) {
    String sql =
        "update gyms set name = ?, timezone = ?, country_code = ?, default_units = ?, settings = ?::jsonb, "
            + "updated_at = ? where id = ? and deleted_at is null";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setString(++n, g.name());
      s.setString(++n, g.timezone());
      s.setString(++n, g.countryCode());
      s.setString(++n, g.defaultUnits());
      s.setString(++n, write(g.settings()));
      s.setTimestamp(++n, Timestamp.from(g.updatedAt()));
      s.setObject(++n, g.id());
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not update the gym", e);
    }
  }

  @Override
  public boolean softDelete(UUID id, Instant when) {
    String sql =
        "update gyms set deleted_at = ?, updated_at = ? where id = ? and deleted_at is null";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int n = 0;
      s.setTimestamp(++n, Timestamp.from(when));
      s.setTimestamp(++n, Timestamp.from(when));
      s.setObject(++n, id);
      return s.executeUpdate() > 0;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not delete the gym", e);
    }
  }

  private String write(Map<String, Object> settings) {
    try {
      return json.writeValueAsString(settings);
    } catch (JacksonException e) {
      throw DomainException.unprocessable("The settings are not valid.");
    }
  }

  private Gym read(ResultSet rs) throws SQLException {
    try {
      return new Gym(
          rs.getObject("id", UUID.class),
          rs.getString("name"),
          rs.getString("slug"),
          rs.getString("timezone"),
          rs.getString("country_code"),
          rs.getString("default_units"),
          json.readValue(rs.getString("settings"), SETTINGS),
          rs.getTimestamp("created_at").toInstant(),
          rs.getTimestamp("updated_at").toInstant());
    } catch (JacksonException e) {
      throw new IllegalStateException("Stored settings are not valid JSON", e);
    }
  }
}
