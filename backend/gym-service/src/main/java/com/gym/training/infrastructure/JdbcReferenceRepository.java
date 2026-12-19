package com.gym.training.infrastructure;

import com.gym.training.domain.ReferenceRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class JdbcReferenceRepository implements ReferenceRepository {

  private final AgroalDataSource dataSource;

  public JdbcReferenceRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public List<Muscle> muscles(int afterId, int limit) {
    String sql =
        "select id, code, name, muscle_group from muscles where id > ? order by id limit ?";
    List<Muscle> rows = new ArrayList<>();
    query(
        sql,
        afterId,
        limit,
        rs ->
            rows.add(
                new Muscle(
                    rs.getInt("id"),
                    rs.getString("code"),
                    rs.getString("name"),
                    rs.getString("muscle_group"))));
    return rows;
  }

  @Override
  public List<Equipment> equipment(int afterId, int limit) {
    String sql = "select id, code, name from equipment where id > ? order by id limit ?";
    List<Equipment> rows = new ArrayList<>();
    query(
        sql,
        afterId,
        limit,
        rs -> rows.add(new Equipment(rs.getInt("id"), rs.getString("code"), rs.getString("name"))));
    return rows;
  }

  private interface RowReader {
    void read(ResultSet rs) throws SQLException;
  }

  private void query(String sql, int afterId, int limit, RowReader reader) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setInt(1, afterId);
      s.setInt(2, limit);
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          reader.read(rs);
        }
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read reference data", e);
    }
  }
}
