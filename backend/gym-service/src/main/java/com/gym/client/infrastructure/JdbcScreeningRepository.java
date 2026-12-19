package com.gym.client.infrastructure;

import com.gym.client.domain.Screening;
import com.gym.client.domain.ScreeningRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@ApplicationScoped
public class JdbcScreeningRepository implements ScreeningRepository {

  private static final TypeReference<LinkedHashMap<String, Boolean>> ANSWERS =
      new TypeReference<>() {};
  private static final String COLUMNS =
      "id, gym_id, client_id, screening_type::text, answers::text, any_yes, clearance_required, "
          + "clearance_recorded_at, clearance_note, signed_at, signed_name, created_at";

  private final AgroalDataSource dataSource;
  private final ObjectMapper json;

  public JdbcScreeningRepository(AgroalDataSource dataSource, ObjectMapper json) {
    this.dataSource = dataSource;
    this.json = json;
  }

  @Override
  public void add(Screening s) {
    String sql =
        "insert into health_screenings (id, gym_id, client_id, screening_type, answers, any_yes, "
            + "clearance_required, signed_at, signed_name, created_at) "
            + "values (?, ?, ?, ?::screening_type, ?::jsonb, ?, ?, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement st = c.prepareStatement(sql)) {
      int n = 0;
      st.setObject(++n, s.id());
      st.setObject(++n, s.gymId());
      st.setObject(++n, s.clientId());
      st.setString(++n, s.screeningType());
      st.setString(++n, json.writeValueAsString(s.answers()));
      st.setBoolean(++n, s.anyYes());
      st.setBoolean(++n, s.clearanceRequired());
      st.setTimestamp(++n, Timestamp.from(s.signedAt()));
      st.setString(++n, s.signedName());
      st.setTimestamp(++n, Timestamp.from(s.createdAt()));
      st.executeUpdate();
    } catch (SQLException | JacksonException e) {
      throw new IllegalStateException("Could not save the screening", e);
    }
  }

  @Override
  public Optional<Screening> find(UUID clientId, UUID screeningId) {
    String sql = "select " + COLUMNS + " from health_screenings where id = ? and client_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement st = c.prepareStatement(sql)) {
      st.setObject(1, screeningId);
      st.setObject(2, clientId);
      try (ResultSet rs = st.executeQuery()) {
        return rs.next() ? Optional.of(read(rs)) : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the screening", e);
    }
  }

  @Override
  public List<Screening> list(UUID clientId, Cursor after, int limit) {
    StringBuilder sql =
        new StringBuilder("select " + COLUMNS + " from health_screenings where client_id = ?");
    if (after != null) {
      sql.append(" and (created_at, id) < (?, ?)");
    }
    sql.append(" order by created_at desc, id desc limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement st = c.prepareStatement(sql.toString())) {
      int n = 0;
      st.setObject(++n, clientId);
      if (after != null) {
        st.setTimestamp(++n, Timestamp.from(after.createdAt()));
        st.setObject(++n, after.id());
      }
      st.setInt(++n, limit);
      List<Screening> rows = new ArrayList<>();
      try (ResultSet rs = st.executeQuery()) {
        while (rs.next()) {
          rows.add(read(rs));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read screenings", e);
    }
  }

  @Override
  public Optional<Screening> latest(UUID clientId) {
    List<Screening> rows = list(clientId, null, 1);
    return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
  }

  @Override
  public void saveClearance(Screening s) {
    String sql =
        "update health_screenings set clearance_recorded_at = ?, clearance_note = ? where id = ? and client_id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement st = c.prepareStatement(sql)) {
      int n = 0;
      st.setTimestamp(++n, Timestamp.from(s.clearanceRecordedAt()));
      st.setString(++n, s.clearanceNote());
      st.setObject(++n, s.id());
      st.setObject(++n, s.clientId());
      st.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not save the clearance", e);
    }
  }

  private Screening read(ResultSet rs) throws SQLException {
    try {
      Map<String, Boolean> answers = json.readValue(rs.getString("answers"), ANSWERS);
      Timestamp cleared = rs.getTimestamp("clearance_recorded_at");
      return new Screening(
          rs.getObject("id", UUID.class),
          rs.getObject("gym_id", UUID.class),
          rs.getObject("client_id", UUID.class),
          rs.getString("screening_type"),
          answers,
          rs.getBoolean("any_yes"),
          rs.getBoolean("clearance_required"),
          cleared == null ? null : cleared.toInstant(),
          rs.getString("clearance_note"),
          rs.getTimestamp("signed_at").toInstant(),
          rs.getString("signed_name"),
          rs.getTimestamp("created_at").toInstant());
    } catch (JacksonException e) {
      throw new IllegalStateException("Stored answers are not valid JSON", e);
    }
  }
}
