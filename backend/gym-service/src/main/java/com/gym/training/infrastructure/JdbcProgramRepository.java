package com.gym.training.infrastructure;

import com.gym.training.domain.Exercise;
import com.gym.training.domain.Program;
import com.gym.training.domain.ProgramRepository;
import com.gym.training.domain.WeeklyVolume;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@ApplicationScoped
public class JdbcProgramRepository implements ProgramRepository {

  private static final TypeReference<Map<String, Object>> RULE = new TypeReference<>() {};
  private static final String HEADER =
      "select p.id, p.gym_id, p.client_id, p.name, p.goal_type::text as goal_type, p.training_style_id, p.weeks, "
          + "p.is_template, p.cloned_from, p.status::text as status, p.start_date, p.created_by, p.created_at, "
          + "p.updated_at from programs p where p.gym_id = ?";
  private static final String STAFF_VISIBLE =
      " and (p.is_template or exists (select 1 from gym_memberships a where a.gym_id = p.gym_id and a.user_id = ? "
          + "and a.role = 'gym_admin' and a.status = 'active') or exists (select 1 from client_staff_assignments sa "
          + "join gym_memberships sm on sm.id = sa.staff_membership_id where sa.client_id = p.client_id "
          + "and sm.user_id = ? and sm.status = 'active' and sa.starts_on <= current_date "
          + "and (sa.ends_on is null or sa.ends_on >= current_date)))";
  private static final String CLIENT_VISIBLE =
      " and p.status <> 'draft' and p.client_id in (select cp.id from client_profiles cp "
          + "join gym_memberships gm on gm.id = cp.membership_id where gm.user_id = ? and cp.gym_id = p.gym_id "
          + "and cp.deleted_at is null)";

  private final AgroalDataSource dataSource;
  private final ObjectMapper json;

  public JdbcProgramRepository(AgroalDataSource dataSource, ObjectMapper json) {
    this.dataSource = dataSource;
    this.json = json;
  }

  @Override
  public void add(Program p) {
    String sql =
        "insert into programs (id, gym_id, client_id, name, goal_type, training_style_id, weeks, is_template, "
            + "cloned_from, status, start_date, created_by, created_at, updated_at) "
            + "values (?, ?, ?, ?, ?::goal_type, ?, ?, ?, ?, ?::program_status, ?, ?, ?, ?)";
    inTransaction(
        c -> {
          try (PreparedStatement s = c.prepareStatement(sql)) {
            int i = 0;
            s.setObject(++i, p.id());
            s.setObject(++i, p.gymId());
            s.setObject(++i, p.clientId());
            s.setString(++i, p.name());
            s.setString(++i, p.goalType());
            s.setObject(++i, p.trainingStyleId());
            s.setObject(++i, p.weeks(), Types.SMALLINT);
            s.setBoolean(++i, p.template());
            s.setObject(++i, p.clonedFrom());
            s.setString(++i, p.status());
            s.setDate(++i, date(p.startDate()));
            s.setObject(++i, p.createdBy());
            s.setTimestamp(++i, Timestamp.from(p.createdAt()));
            s.setTimestamp(++i, Timestamp.from(p.updatedAt()));
            s.executeUpdate();
          }
          insertDays(c, p);
        });
  }

  @Override
  public void saveHeader(Program p) {
    String sql =
        "update programs set name = ?, goal_type = ?::goal_type, training_style_id = ?, weeks = ?, "
            + "status = ?::program_status, start_date = ?, updated_at = ? where id = ? and gym_id = ?";
    inTransaction(
        c -> {
          try (PreparedStatement s = c.prepareStatement(sql)) {
            int i = 0;
            s.setString(++i, p.name());
            s.setString(++i, p.goalType());
            s.setObject(++i, p.trainingStyleId());
            s.setObject(++i, p.weeks(), Types.SMALLINT);
            s.setString(++i, p.status());
            s.setDate(++i, date(p.startDate()));
            s.setTimestamp(++i, Timestamp.from(p.updatedAt()));
            s.setObject(++i, p.id());
            s.setObject(++i, p.gymId());
            s.executeUpdate();
          }
        });
  }

  @Override
  public void replaceDays(Program p) {
    inTransaction(
        c -> {
          try (PreparedStatement s =
              c.prepareStatement("delete from program_days where program_id = ?")) {
            s.setObject(1, p.id());
            s.executeUpdate();
          }
          insertDays(c, p);
          try (PreparedStatement s =
              c.prepareStatement("update programs set updated_at = ? where id = ?")) {
            s.setTimestamp(1, Timestamp.from(p.updatedAt()));
            s.setObject(2, p.id());
            s.executeUpdate();
          }
        });
  }

  @Override
  public Optional<Program> find(UUID gymId, UUID programId) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(HEADER + " and p.id = ?")) {
      s.setObject(1, gymId);
      s.setObject(2, programId);
      Program header = null;
      try (ResultSet rs = s.executeQuery()) {
        if (rs.next()) {
          header = header(rs, List.of());
        }
      }
      return header == null ? Optional.empty() : Optional.of(withDays(c, header));
    } catch (SQLException | JacksonException e) {
      throw new IllegalStateException("Could not read the program", e);
    }
  }

  @Override
  public List<Program> list(
      UUID gymId, UUID callerUserId, Scope scope, Filter f, Cursor after, int limit) {
    StringBuilder sql = new StringBuilder(HEADER);
    sql.append(scope == Scope.STAFF ? STAFF_VISIBLE : CLIENT_VISIBLE);
    if (f.clientId() != null) {
      sql.append(" and p.client_id = ?");
    }
    if (f.template() != null) {
      sql.append(" and p.is_template = ?");
    }
    if (f.status() != null) {
      sql.append(" and p.status = ?::program_status");
    }
    if (after != null) {
      sql.append(" and (p.created_at, p.id) < (?, ?)");
    }
    sql.append(" order by p.created_at desc, p.id desc limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql.toString())) {
      int i = 0;
      s.setObject(++i, gymId);
      s.setObject(++i, callerUserId);
      if (scope == Scope.STAFF) {
        s.setObject(++i, callerUserId);
      }
      if (f.clientId() != null) {
        s.setObject(++i, f.clientId());
      }
      if (f.template() != null) {
        s.setBoolean(++i, f.template());
      }
      if (f.status() != null) {
        s.setString(++i, f.status());
      }
      if (after != null) {
        s.setTimestamp(++i, Timestamp.from(after.createdAt()));
        s.setObject(++i, after.id());
      }
      s.setInt(++i, limit);
      List<Program> rows = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          rows.add(header(rs, List.of()));
        }
      }
      return rows;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read programs", e);
    }
  }

  @Override
  public Set<UUID> usableExercises(UUID gymId, Collection<UUID> exerciseIds) {
    Set<UUID> usable = new HashSet<>();
    if (exerciseIds.isEmpty()) {
      return usable;
    }
    String sql =
        "select id from exercises where id = any (?) and is_active and (gym_id is null or gym_id = ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setArray(1, c.createArrayOf("uuid", exerciseIds.toArray()));
      s.setObject(2, gymId);
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          usable.add(rs.getObject(1, UUID.class));
        }
      }
      return usable;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read exercises", e);
    }
  }

  @Override
  public Map<UUID, List<Exercise.MuscleLoad>> muscleLoads(Collection<UUID> exerciseIds) {
    Map<UUID, List<Exercise.MuscleLoad>> loads = new HashMap<>();
    String sql =
        "select exercise_id, muscle_id, role::text as role from exercise_muscles where exercise_id = any (?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setArray(1, c.createArrayOf("uuid", exerciseIds.toArray()));
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          loads
              .computeIfAbsent(rs.getObject("exercise_id", UUID.class), k -> new ArrayList<>())
              .add(new Exercise.MuscleLoad(rs.getInt("muscle_id"), rs.getString("role")));
        }
      }
      return loads;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read muscles", e);
    }
  }

  @Override
  public Optional<WeeklyVolume.Band> bandOf(UUID trainingStyleId) {
    String sql = "select weekly_sets_min, weekly_sets_max from training_styles where id = ?";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, trainingStyleId);
      try (ResultSet rs = s.executeQuery()) {
        if (!rs.next()) {
          return Optional.empty();
        }
        int min = rs.getInt("weekly_sets_min");
        boolean noMin = rs.wasNull();
        int max = rs.getInt("weekly_sets_max");
        boolean noMax = rs.wasNull();
        if (noMin && noMax) {
          return Optional.empty();
        }
        return Optional.of(
            new WeeklyVolume.Band(
                noMin ? WeeklyVolume.DEFAULT_MIN : min, noMax ? WeeklyVolume.DEFAULT_MAX : max));
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the training style", e);
    }
  }

  @Override
  public boolean styleUsable(UUID gymId, UUID trainingStyleId) {
    String sql = "select 1 from training_styles where id = ? and (gym_id is null or gym_id = ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, trainingStyleId);
      s.setObject(2, gymId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the training style", e);
    }
  }

  @Override
  public Optional<Author> authorOf(UUID gymId, UUID userId) {
    String sql =
        "select id, role in ('gym_admin', 'trainer') as coach from gym_memberships "
            + "where gym_id = ? and user_id = ? and status = 'active' "
            + "order by (role in ('gym_admin', 'trainer')) desc, created_at limit 1";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, gymId);
      s.setObject(2, userId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next()
            ? Optional.of(new Author(rs.getObject("id", UUID.class), rs.getBoolean("coach")))
            : Optional.empty();
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the membership", e);
    }
  }

  private interface Work {
    void run(Connection c) throws SQLException, JacksonException;
  }

  private void inTransaction(Work work) {
    try (Connection c = dataSource.getConnection()) {
      c.setAutoCommit(false);
      try {
        work.run(c);
        c.commit();
      } catch (SQLException | RuntimeException e) {
        c.rollback();
        throw e;
      }
    } catch (SQLException e) {
      throw new IllegalStateException("Could not save the program", e);
    }
  }

  private void insertDays(Connection c, Program p) throws SQLException, JacksonException {
    String daySql =
        "insert into program_days (id, gym_id, program_id, week_no, day_no, label) values (?, ?, ?, ?, ?, ?)";
    String lineSql =
        "insert into program_day_exercises (id, gym_id, program_day_id, exercise_id, position, sets, rep_min, "
            + "rep_max, target_rir, rest_sec, tempo, superset_group, progression_rule, notes) "
            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb, ?)";
    try (PreparedStatement days = c.prepareStatement(daySql);
        PreparedStatement lines = c.prepareStatement(lineSql)) {
      for (Program.Day d : p.days()) {
        int i = 0;
        days.setObject(++i, d.id());
        days.setObject(++i, p.gymId());
        days.setObject(++i, p.id());
        days.setInt(++i, d.weekNo());
        days.setInt(++i, d.dayNo());
        days.setString(++i, d.label());
        days.addBatch();
      }
      days.executeBatch();
      for (Program.Day d : p.days()) {
        for (Program.Line l : d.lines()) {
          int i = 0;
          lines.setObject(++i, l.id());
          lines.setObject(++i, p.gymId());
          lines.setObject(++i, d.id());
          lines.setObject(++i, l.exerciseId());
          lines.setInt(++i, l.position());
          lines.setInt(++i, l.sets());
          lines.setObject(++i, l.repMin(), Types.SMALLINT);
          lines.setObject(++i, l.repMax(), Types.SMALLINT);
          lines.setObject(++i, l.targetRir(), Types.NUMERIC);
          lines.setObject(++i, l.restSec(), Types.SMALLINT);
          lines.setString(++i, l.tempo());
          lines.setObject(++i, l.supersetGroup(), Types.SMALLINT);
          lines.setString(
              ++i,
              l.progressionRule() == null ? null : json.writeValueAsString(l.progressionRule()));
          lines.setString(++i, l.notes());
          lines.addBatch();
        }
      }
      lines.executeBatch();
    }
  }

  private Program withDays(Connection c, Program header) throws SQLException, JacksonException {
    Map<UUID, List<Program.Line>> linesByDay = new HashMap<>();
    String lineSql =
        "select l.id, l.program_day_id, l.exercise_id, l.position, l.sets, l.rep_min, l.rep_max, l.target_rir::float8 "
            + "as target_rir, l.rest_sec, l.tempo, l.superset_group, l.progression_rule::text as rule, l.notes "
            + "from program_day_exercises l join program_days d on d.id = l.program_day_id "
            + "where d.program_id = ? order by l.position";
    try (PreparedStatement s = c.prepareStatement(lineSql)) {
      s.setObject(1, header.id());
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          linesByDay
              .computeIfAbsent(rs.getObject("program_day_id", UUID.class), k -> new ArrayList<>())
              .add(line(rs));
        }
      }
    }
    List<Program.Day> days = new ArrayList<>();
    String daySql =
        "select id, week_no, day_no, label from program_days where program_id = ? order by week_no, day_no";
    try (PreparedStatement s = c.prepareStatement(daySql)) {
      s.setObject(1, header.id());
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          UUID id = rs.getObject("id", UUID.class);
          days.add(
              new Program.Day(
                  id,
                  rs.getInt("week_no"),
                  rs.getInt("day_no"),
                  rs.getString("label"),
                  linesByDay.getOrDefault(id, List.of())));
        }
      }
    }
    return new Program(
        header.id(),
        header.gymId(),
        header.clientId(),
        header.name(),
        header.goalType(),
        header.trainingStyleId(),
        header.weeks(),
        header.template(),
        header.clonedFrom(),
        header.status(),
        header.startDate(),
        header.createdBy(),
        header.createdAt(),
        header.updatedAt(),
        days);
  }

  private Program.Line line(ResultSet rs) throws SQLException, JacksonException {
    String rule = rs.getString("rule");
    return new Program.Line(
        rs.getObject("id", UUID.class),
        rs.getObject("exercise_id", UUID.class),
        rs.getInt("position"),
        rs.getInt("sets"),
        integer(rs, "rep_min"),
        integer(rs, "rep_max"),
        rs.getObject("target_rir") == null ? null : rs.getDouble("target_rir"),
        integer(rs, "rest_sec"),
        rs.getString("tempo"),
        integer(rs, "superset_group"),
        rule == null ? null : json.readValue(rule, RULE),
        rs.getString("notes"));
  }

  private static Integer integer(ResultSet rs, String column) throws SQLException {
    int value = rs.getInt(column);
    return rs.wasNull() ? null : value;
  }

  private static Program header(ResultSet rs, List<Program.Day> days) throws SQLException {
    Date start = rs.getDate("start_date");
    return new Program(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("client_id", UUID.class),
        rs.getString("name"),
        rs.getString("goal_type"),
        rs.getObject("training_style_id", UUID.class),
        integer(rs, "weeks"),
        rs.getBoolean("is_template"),
        rs.getObject("cloned_from", UUID.class),
        rs.getString("status"),
        start == null ? null : start.toLocalDate(),
        rs.getObject("created_by", UUID.class),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant(),
        days);
  }

  private static Date date(LocalDate value) {
    return value == null ? null : Date.valueOf(value);
  }
}
