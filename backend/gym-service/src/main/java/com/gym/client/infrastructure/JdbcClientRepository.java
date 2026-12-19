package com.gym.client.infrastructure;

import com.gym.client.domain.Client;
import com.gym.client.domain.ClientRepository;
import com.gym.shared.domain.DomainException;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Array;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class JdbcClientRepository implements ClientRepository {

  private static final String UNIQUE_VIOLATION = "23505";
  private static final String SELECT =
      "select cp.id, cp.gym_id, cp.membership_id, gm.user_id, cp.date_of_birth, cp.sex_for_formulas::text, "
          + "cp.gender_identity, cp.height_cm::float8 as height_cm, cp.training_experience::text, cp.days_per_week, "
          + "cp.equipment_access::text, cp.activity_level::text, cp.emergency_contact_name, "
          + "cp.emergency_contact_phone, cp.notes, cp.created_at, cp.updated_at, u.email, u.full_name, "
          + "u.preferred_name, u.phone, gm.status::text as membership_status "
          + "from client_profiles cp join gym_memberships gm on gm.id = cp.membership_id "
          + "join users u on u.id = gm.user_id where cp.gym_id = ? and cp.deleted_at is null";
  private static final String VISIBLE_TO_CALLER =
      " and (exists (select 1 from gym_memberships a where a.gym_id = cp.gym_id and a.user_id = ? "
          + "and a.role = 'gym_admin' and a.status = 'active') or exists (select 1 from client_staff_assignments sa "
          + "join gym_memberships sm on sm.id = sa.staff_membership_id where sa.client_id = cp.id "
          + "and sm.user_id = ? and sm.status = 'active' and sa.starts_on <= current_date "
          + "and (sa.ends_on is null or sa.ends_on >= current_date)))";
  private static final String ASSIGNED_STAFF =
      "select sa.client_id, sa.staff_membership_id, sa.assignment_role::text, u.full_name "
          + "from client_staff_assignments sa join gym_memberships sm on sm.id = sa.staff_membership_id "
          + "join users u on u.id = sm.user_id where sa.client_id = any (?) and sa.starts_on <= current_date "
          + "and (sa.ends_on is null or sa.ends_on >= current_date) order by sa.created_at";

  private final AgroalDataSource dataSource;

  public JdbcClientRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public UUID create(UUID gymId, UUID creatorUserId, Client.NewClient n) {
    String sql =
        "select create_client(?, ?, ?, ?, ?, ?, ?::date, ?::sex_for_formulas, ?, ?::numeric, ?::experience_level, ?::smallint, "
            + "?::equipment_access, ?::activity_level, ?, ?, ?)";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int i = 0;
      s.setObject(++i, gymId);
      s.setObject(++i, creatorUserId);
      s.setString(++i, n.person().email());
      s.setString(++i, n.person().fullName());
      s.setString(++i, n.person().preferredName());
      s.setString(++i, n.person().phone());
      s.setDate(++i, Date.valueOf(n.dateOfBirth()));
      s.setString(++i, n.sexForFormulas());
      s.setString(++i, n.genderIdentity());
      s.setDouble(++i, n.heightCm());
      s.setString(++i, n.trainingExperience());
      s.setObject(++i, n.daysPerWeek(), Types.SMALLINT);
      s.setString(++i, n.equipmentAccess());
      s.setString(++i, n.activityLevel());
      s.setString(++i, n.emergencyContactName());
      s.setString(++i, n.emergencyContactPhone());
      s.setString(++i, n.notes());
      try (ResultSet rs = s.executeQuery()) {
        rs.next();
        return rs.getObject(1, UUID.class);
      }
    } catch (SQLException e) {
      if (UNIQUE_VIOLATION.equals(e.getSQLState())) {
        throw DomainException.conflict("That person is already a client of this gym.");
      }
      throw new IllegalStateException("Could not create the client", e);
    }
  }

  @Override
  public Optional<Client> find(UUID gymId, UUID clientId) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(SELECT + " and cp.id = ?")) {
      s.setObject(1, gymId);
      s.setObject(2, clientId);
      List<Client> rows = read(c, s);
      return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read the client", e);
    }
  }

  @Override
  public List<Client> list(UUID gymId, UUID callerUserId, Filter f, Cursor after, int limit) {
    StringBuilder sql = new StringBuilder(SELECT).append(VISIBLE_TO_CALLER);
    if (f.query() != null) {
      sql.append(" and (u.full_name ilike ? or u.email ilike ?)");
    }
    if (f.membershipStatus() != null) {
      sql.append(" and gm.status = ?::membership_status");
    }
    if (f.staffMembershipId() != null) {
      sql.append(
          " and exists (select 1 from client_staff_assignments x where x.client_id = cp.id "
              + "and x.staff_membership_id = ? and (x.ends_on is null or x.ends_on >= current_date))");
    }
    if (after != null) {
      sql.append(" and (cp.created_at, cp.id) < (?, ?)");
    }
    sql.append(" order by cp.created_at desc, cp.id desc limit ?");
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql.toString())) {
      int i = 0;
      s.setObject(++i, gymId);
      s.setObject(++i, callerUserId);
      s.setObject(++i, callerUserId);
      if (f.query() != null) {
        String like =
            "%" + f.query().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        s.setString(++i, like);
        s.setString(++i, like);
      }
      if (f.membershipStatus() != null) {
        s.setString(++i, f.membershipStatus());
      }
      if (f.staffMembershipId() != null) {
        s.setObject(++i, f.staffMembershipId());
      }
      if (after != null) {
        s.setTimestamp(++i, Timestamp.from(after.createdAt()));
        s.setObject(++i, after.id());
      }
      s.setInt(++i, limit);
      return read(c, s);
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read clients", e);
    }
  }

  @Override
  public void save(Client k) {
    String sql =
        "update client_profiles set date_of_birth = ?, sex_for_formulas = ?::sex_for_formulas, gender_identity = ?, "
            + "height_cm = ?, training_experience = ?::experience_level, days_per_week = ?, "
            + "equipment_access = ?::equipment_access, activity_level = ?::activity_level, "
            + "emergency_contact_name = ?, emergency_contact_phone = ?, notes = ?, updated_at = ? "
            + "where id = ? and gym_id = ? and deleted_at is null";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int i = 0;
      s.setDate(++i, Date.valueOf(k.dateOfBirth()));
      s.setString(++i, k.sexForFormulas());
      s.setString(++i, k.genderIdentity());
      s.setDouble(++i, k.heightCm());
      s.setString(++i, k.trainingExperience());
      s.setObject(++i, k.daysPerWeek(), Types.SMALLINT);
      s.setString(++i, k.equipmentAccess());
      s.setString(++i, k.activityLevel());
      s.setString(++i, k.emergencyContactName());
      s.setString(++i, k.emergencyContactPhone());
      s.setString(++i, k.notes());
      s.setTimestamp(++i, Timestamp.from(k.updatedAt()));
      s.setObject(++i, k.id());
      s.setObject(++i, k.gymId());
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not update the client", e);
    }
  }

  @Override
  public boolean softDelete(UUID gymId, UUID clientId, Instant when) {
    String sql =
        "update client_profiles set deleted_at = ?, updated_at = ? where id = ? and gym_id = ? and deleted_at is null";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      int i = 0;
      s.setTimestamp(++i, Timestamp.from(when));
      s.setTimestamp(++i, Timestamp.from(when));
      s.setObject(++i, clientId);
      s.setObject(++i, gymId);
      return s.executeUpdate() > 0;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not delete the client", e);
    }
  }

  private static List<Client> read(Connection c, PreparedStatement s) throws SQLException {
    List<Client> rows = new ArrayList<>();
    List<UUID> ids = new ArrayList<>();
    try (ResultSet rs = s.executeQuery()) {
      while (rs.next()) {
        Client client = map(rs);
        rows.add(client);
        ids.add(client.id());
      }
    }
    if (rows.isEmpty()) {
      return rows;
    }
    Map<UUID, List<Client.AssignedStaff>> staff = staffOf(c, ids);
    List<Client> withStaff = new ArrayList<>();
    for (Client k : rows) {
      withStaff.add(withStaff(k, staff.getOrDefault(k.id(), List.of())));
    }
    return withStaff;
  }

  private static Map<UUID, List<Client.AssignedStaff>> staffOf(Connection c, List<UUID> ids)
      throws SQLException {
    Array array = c.createArrayOf("uuid", ids.toArray());
    Map<UUID, List<Client.AssignedStaff>> byClient = new HashMap<>();
    try (PreparedStatement s = c.prepareStatement(ASSIGNED_STAFF)) {
      s.setArray(1, array);
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          byClient
              .computeIfAbsent(rs.getObject("client_id", UUID.class), k -> new ArrayList<>())
              .add(
                  new Client.AssignedStaff(
                      rs.getObject("staff_membership_id", UUID.class),
                      rs.getString("assignment_role"),
                      rs.getString("full_name")));
        }
      }
    }
    return byClient;
  }

  private static Client withStaff(Client k, List<Client.AssignedStaff> staff) {
    return new Client(
        k.id(),
        k.gymId(),
        k.membershipId(),
        k.userId(),
        k.dateOfBirth(),
        k.sexForFormulas(),
        k.genderIdentity(),
        k.heightCm(),
        k.trainingExperience(),
        k.daysPerWeek(),
        k.equipmentAccess(),
        k.activityLevel(),
        k.emergencyContactName(),
        k.emergencyContactPhone(),
        k.notes(),
        k.createdAt(),
        k.updatedAt(),
        k.person(),
        k.membershipStatus(),
        List.copyOf(staff));
  }

  private static Client map(ResultSet rs) throws SQLException {
    int days = rs.getInt("days_per_week");
    Integer daysPerWeek = rs.wasNull() ? null : days;
    return new Client(
        rs.getObject("id", UUID.class),
        rs.getObject("gym_id", UUID.class),
        rs.getObject("membership_id", UUID.class),
        rs.getObject("user_id", UUID.class),
        rs.getDate("date_of_birth").toLocalDate(),
        rs.getString("sex_for_formulas"),
        rs.getString("gender_identity"),
        rs.getDouble("height_cm"),
        rs.getString("training_experience"),
        daysPerWeek,
        rs.getString("equipment_access"),
        rs.getString("activity_level"),
        rs.getString("emergency_contact_name"),
        rs.getString("emergency_contact_phone"),
        rs.getString("notes"),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant(),
        new Client.Person(
            rs.getString("email"),
            rs.getString("full_name"),
            rs.getString("preferred_name"),
            rs.getString("phone")),
        rs.getString("membership_status"),
        List.of());
  }
}
