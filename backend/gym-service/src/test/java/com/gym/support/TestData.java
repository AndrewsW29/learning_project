package com.gym.support;

import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Creates the people and records tests need, straight in the database (the superuser skips tenant
 * rules).
 */
@ApplicationScoped
public class TestData {

  /** A person in a gym: the user, the token subject and the membership. */
  public record Member(UUID userId, String subject, UUID membershipId, UUID gymId, String role) {

    /** A signed token for this person, with the gyms they belong to. */
    public String token(UUID... gyms) {
      List<String> gymIds = java.util.Arrays.stream(gyms).map(UUID::toString).toList();
      return TestTokens.forUser(
          subject, Set.of(role), gymIds.isEmpty() ? List.of(gymId.toString()) : gymIds);
    }
  }

  @Inject AgroalDataSource dataSource;

  public UUID gym() {
    UUID id = UUID.randomUUID();
    run(
        "insert into gyms (id, name, slug, timezone, country_code) values (?, 'Test gym', ?, 'UTC', 'US')",
        id,
        "g-" + id);
    return id;
  }

  public Member member(UUID gym, String role) {
    UUID user = UUID.randomUUID();
    String subject = "sub-" + user;
    run(
        "insert into users (id, email, full_name, auth_subject) values (?, ?, ?, ?)",
        user,
        user + "@test.gym",
        "Person " + role,
        subject);
    UUID membership = UUID.randomUUID();
    run(
        "insert into gym_memberships (id, gym_id, user_id, role) values (?, ?, ?, ?::gym_role)",
        membership,
        gym,
        user,
        role);
    return new Member(user, subject, membership, gym, role);
  }

  /** A client profile for a member whose role is client. Returns the client id. */
  public UUID clientProfile(Member clientMember) {
    UUID id = UUID.randomUUID();
    run(
        "insert into client_profiles (id, gym_id, membership_id, date_of_birth, sex_for_formulas, height_cm) "
            + "values (?, ?, ?, date '1990-05-01', 'male', 178)",
        id,
        clientMember.gymId(),
        clientMember.membershipId());
    return id;
  }

  /** Adds an existing person to another gym with another role. */
  public UUID addMembership(Member person, UUID gym, String role) {
    UUID id = UUID.randomUUID();
    run(
        "insert into gym_memberships (id, gym_id, user_id, role) values (?, ?, ?, ?::gym_role)",
        id,
        gym,
        person.userId(),
        role);
    return id;
  }

  /** The person whose user email is [email], as a member of [gym] with the client role. */
  public Member memberByEmail(UUID gym, String email) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s =
            c.prepareStatement(
                "select u.id, u.auth_subject, gm.id from users u join gym_memberships gm on gm.user_id = u.id "
                    + "where lower(u.email) = lower(?) and gm.gym_id = ?")) {
      s.setString(1, email);
      s.setObject(2, gym);
      try (java.sql.ResultSet rs = s.executeQuery()) {
        rs.next();
        UUID userId = rs.getObject(1, UUID.class);
        String subject = "sub-" + userId;
        try (PreparedStatement set =
            c.prepareStatement("update users set auth_subject = ? where id = ?")) {
          set.setString(1, subject);
          set.setObject(2, userId);
          set.executeUpdate();
        }
        return new Member(userId, subject, rs.getObject(3, UUID.class), gym, "client");
      }
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  public String emailOf(Member person) {
    return person.userId() + "@test.gym";
  }

  public void closeGym(UUID gym) {
    run("update gyms set deleted_at = now() where id = ?", gym);
  }

  /**
   * A platform admin: a user listed in platform_admins. The token carries the platform_admin role.
   */
  public Member platformAdmin() {
    Member admin = member(gym(), "gym_admin");
    run("insert into platform_admins (user_id) values (?)", admin.userId());
    return new Member(
        admin.userId(), admin.subject(), admin.membershipId(), admin.gymId(), "platform_admin");
  }

  public void assign(Member staff, UUID clientId, String assignmentRole) {
    run(
        "insert into client_staff_assignments (gym_id, client_id, staff_membership_id, assignment_role) values (?, ?, ?, ?::gym_role)",
        staff.gymId(),
        clientId,
        staff.membershipId(),
        assignmentRole);
  }

  /** Runs any SQL straight on the database (the superuser skips tenant rules). */
  public void sql(String sql, Object... params) {
    run(sql, params);
  }

  private void run(String sql, Object... params) {
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      for (int i = 0; i < params.length; i++) {
        s.setObject(i + 1, params[i]);
      }
      s.executeUpdate();
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }
}
