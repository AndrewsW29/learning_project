package com.gym.training.infrastructure;

import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.ExerciseRepository;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JdbcExerciseRepository implements ExerciseRepository {

  private static final String SELECT =
      "select e.id, e.gym_id, e.name, e.category::text, e.movement_pattern::text, e.mechanics::text, "
          + "e.is_unilateral, e.logging_type::text, e.difficulty::text, e.instructions, e.video_url, "
          + "e.cloned_from, e.is_active, e.created_at, e.updated_at, lower(e.name) as sort_key "
          + "from exercises e where (e.gym_id is null or e.gym_id = ?)";

  private static final String UNIQUE_VIOLATION = "23505";

  private final AgroalDataSource dataSource;

  public JdbcExerciseRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public Optional<Exercise> find(UUID gymId, UUID exerciseId) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(SELECT + " and e.id = ?")) {
      s.setObject(1, gymId);
      s.setObject(2, exerciseId);
      List<Exercise> rows = withChildren(c, s);
      return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the exercise", e);
    }
  }

  @Override
  public void add(Exercise e) {
    String sql =
        "insert into exercises (id, gym_id, name, category, movement_pattern, mechanics, is_unilateral, "
            + "logging_type, difficulty, instructions, video_url, cloned_from, is_active, created_at, updated_at) "
            + "values (?, ?, ?, ?::exercise_category, ?::movement_pattern, ?::exercise_mechanics, ?, "
            + "?::logging_type, ?::experience_level, ?, ?, ?, ?, ?, ?)";
    write(e, sql, true);
  }

  @Override
  public void save(Exercise e) {
    String sql =
        "update exercises set name = ?, category = ?::exercise_category, movement_pattern = ?::movement_pattern, "
            + "mechanics = ?::exercise_mechanics, is_unilateral = ?, logging_type = ?::logging_type, "
            + "difficulty = ?::experience_level, instructions = ?, video_url = ?, is_active = ?, updated_at = ? "
            + "where id = ? and gym_id = ?";
    write(e, sql, false);
  }

  private void write(Exercise e, String sql, boolean insert) {
    try (Connection c = dataSource.getConnection()) {
      c.setAutoCommit(false);
      try (PreparedStatement s = c.prepareStatement(sql)) {
        int i = 0;
        if (insert) {
          s.setObject(++i, e.id());
          s.setObject(++i, e.gymId());
        }
        s.setString(++i, e.name());
        s.setString(++i, e.category());
        s.setString(++i, e.movementPattern());
        s.setString(++i, e.mechanics());
        s.setBoolean(++i, e.unilateral());
        s.setString(++i, e.loggingType());
        s.setString(++i, e.difficulty());
        s.setString(++i, e.instructions());
        s.setString(++i, e.videoUrl());
        if (insert) {
          s.setObject(++i, e.clonedFrom());
          s.setBoolean(++i, e.active());
          s.setTimestamp(++i, Timestamp.from(e.createdAt()));
          s.setTimestamp(++i, Timestamp.from(e.updatedAt()));
        } else {
          s.setBoolean(++i, e.active());
          s.setTimestamp(++i, Timestamp.from(e.updatedAt()));
          s.setObject(++i, e.id());
          s.setObject(++i, e.gymId());
        }
        s.executeUpdate();
        replaceLinks(c, e);
        c.commit();
      } catch (SQLException ex) {
        c.rollback();
        throw ex;
      }
    } catch (SQLException ex) {
      if (UNIQUE_VIOLATION.equals(ex.getSQLState())) {
        throw DomainException.conflict("The gym already has an exercise with that name.");
      }
      throw new IllegalStateException("Could not save the exercise", ex);
    }
  }

  private static void replaceLinks(Connection c, Exercise e) throws SQLException {
    for (String table :
        new String[] {"exercise_muscles", "exercise_equipment", "exercise_contraindications"}) {
      try (PreparedStatement s =
          c.prepareStatement("delete from " + table + " where exercise_id = ?")) {
        s.setObject(1, e.id());
        s.executeUpdate();
      }
    }
    try (PreparedStatement s =
        c.prepareStatement(
            "insert into exercise_muscles (exercise_id, muscle_id, role, gym_id) values (?, ?, ?::muscle_role, ?)")) {
      for (Exercise.MuscleLoad m : e.muscles()) {
        int i = 0;
        s.setObject(++i, e.id());
        s.setInt(++i, m.muscleId());
        s.setString(++i, m.role());
        s.setObject(++i, e.gymId());
        s.addBatch();
      }
      s.executeBatch();
    }
    try (PreparedStatement s =
        c.prepareStatement(
            "insert into exercise_equipment (exercise_id, equipment_id, gym_id) values (?, ?, ?)")) {
      for (Integer id : e.equipmentIds()) {
        int i = 0;
        s.setObject(++i, e.id());
        s.setInt(++i, id);
        s.setObject(++i, e.gymId());
        s.addBatch();
      }
      s.executeBatch();
    }
    try (PreparedStatement s =
        c.prepareStatement(
            "insert into exercise_contraindications (exercise_id, body_region, note, gym_id) "
                + "values (?, ?::body_region, ?, ?)")) {
      for (Exercise.Contraindication k : e.contraindications()) {
        int i = 0;
        s.setObject(++i, e.id());
        s.setString(++i, k.bodyRegion());
        s.setString(++i, k.note());
        s.setObject(++i, e.gymId());
        s.addBatch();
      }
      s.executeBatch();
    }
  }

  @Override
  public List<Exercise> search(UUID gymId, Filter f, Cursor after, int limit) {
    StringBuilder sql = new StringBuilder(SELECT).append(" and e.is_active");
    List<Object> params = new ArrayList<>();
    params.add(gymId);
    if (f.query() != null) {
      sql.append(" and e.name ilike ? escape '\\'");
      params.add(
          "%" + f.query().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%");
    }
    if (f.category() != null) {
      sql.append(" and e.category = ?::exercise_category");
      params.add(f.category());
    }
    if (f.movementPattern() != null) {
      sql.append(" and e.movement_pattern = ?::movement_pattern");
      params.add(f.movementPattern());
    }
    if (f.difficulty() != null) {
      sql.append(" and e.difficulty = ?::experience_level");
      params.add(f.difficulty());
    }
    if (f.muscleCode() != null) {
      sql.append(
          " and exists (select 1 from exercise_muscles em join muscles m on m.id = em.muscle_id "
              + "where em.exercise_id = e.id and m.code = ?)");
      params.add(f.muscleCode());
    }
    if (f.equipmentCode() != null) {
      sql.append(
          " and exists (select 1 from exercise_equipment ee join equipment q on q.id = ee.equipment_id "
              + "where ee.exercise_id = e.id and q.code = ?)");
      params.add(f.equipmentCode());
    }
    boolean hiding = !f.hideContraindicatedFor().isEmpty();
    if (hiding) {
      sql.append(
          " and not exists (select 1 from exercise_contraindications c where c.exercise_id = e.id "
              + "and c.body_region::text = any (?))");
    }
    if (after != null) {
      sql.append(" and (lower(e.name), e.id) > (?, ?)");
    }
    sql.append(" order by lower(e.name), e.id limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql.toString())) {
      int i = 0;
      for (Object p : params) {
        s.setObject(++i, p);
      }
      if (hiding) {
        s.setArray(++i, c.createArrayOf("text", f.hideContraindicatedFor().toArray()));
      }
      if (after != null) {
        s.setString(++i, after.sortKey());
        s.setObject(++i, after.id());
      }
      s.setInt(++i, limit);
      return withChildren(c, s);
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read exercises", e);
    }
  }

  private static List<Exercise> withChildren(Connection c, PreparedStatement s)
      throws SQLException {
    List<Exercise> rows = new ArrayList<>();
    List<UUID> ids = new ArrayList<>();
    try (ResultSet rs = s.executeQuery()) {
      while (rs.next()) {
        Exercise e = map(rs);
        rows.add(e);
        ids.add(e.id());
      }
    }
    if (rows.isEmpty()) {
      return rows;
    }
    Array idArray = c.createArrayOf("uuid", ids.toArray());
    Map<UUID, List<Exercise.MuscleLoad>> muscles = new HashMap<>();
    Map<UUID, List<Integer>> equipment = new HashMap<>();
    Map<UUID, List<Exercise.Contraindication>> contra = new HashMap<>();
    collect(
        c,
        "select exercise_id, muscle_id, role::text from exercise_muscles where exercise_id = any (?) order by muscle_id",
        idArray,
        rs ->
            muscles
                .computeIfAbsent(rs.getObject("exercise_id", UUID.class), k -> new ArrayList<>())
                .add(new Exercise.MuscleLoad(rs.getInt("muscle_id"), rs.getString("role"))));
    collect(
        c,
        "select exercise_id, equipment_id from exercise_equipment where exercise_id = any (?) order by equipment_id",
        idArray,
        rs ->
            equipment
                .computeIfAbsent(rs.getObject("exercise_id", UUID.class), k -> new ArrayList<>())
                .add(rs.getInt("equipment_id")));
    collect(
        c,
        "select exercise_id, body_region::text as body_region, note from exercise_contraindications where exercise_id = any (?) order by body_region",
        idArray,
        rs ->
            contra
                .computeIfAbsent(rs.getObject("exercise_id", UUID.class), k -> new ArrayList<>())
                .add(
                    new Exercise.Contraindication(
                        rs.getString("body_region"), rs.getString("note"))));
    List<Exercise> full = new ArrayList<>();
    for (Exercise e : rows) {
      full.add(
          new Exercise(
              e.id(),
              e.gymId(),
              e.name(),
              e.category(),
              e.movementPattern(),
              e.mechanics(),
              e.unilateral(),
              e.loggingType(),
              e.difficulty(),
              e.instructions(),
              e.videoUrl(),
              e.clonedFrom(),
              e.active(),
              e.createdAt(),
              e.updatedAt(),
              muscles.getOrDefault(e.id(), List.of()),
              equipment.getOrDefault(e.id(), List.of()),
              contra.getOrDefault(e.id(), List.of())));
    }
    return full;
  }

  private interface RowReader {
    void read(ResultSet rs) throws SQLException;
  }

  private static void collect(Connection c, String sql, Array ids, RowReader reader)
      throws SQLException {
    try (PreparedStatement s = c.prepareStatement(sql)) {
      s.setArray(1, ids);
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          reader.read(rs);
        }
      }
    }
  }

  private static Exercise map(ResultSet rs) throws SQLException {
    return new Exercise(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getString("name"),
        rs.getString("category"),
        rs.getString("movement_pattern"),
        rs.getString("mechanics"),
        rs.getBoolean("is_unilateral"),
        rs.getString("logging_type"),
        rs.getString("difficulty"),
        rs.getString("instructions"),
        rs.getString("video_url"),
        rs.getObject("cloned_from", UUID.class),
        rs.getBoolean("is_active"),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant(),
        List.of(),
        List.of(),
        List.of());
  }
}
