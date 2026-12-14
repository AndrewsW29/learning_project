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

  public void assign(Member staff, UUID clientId, String assignmentRole) {
    run(
        "insert into client_staff_assignments (gym_id, client_id, staff_membership_id, assignment_role) values (?, ?, ?, ?::gym_role)",
        staff.gymId(),
        clientId,
        staff.membershipId(),
        assignmentRole);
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
