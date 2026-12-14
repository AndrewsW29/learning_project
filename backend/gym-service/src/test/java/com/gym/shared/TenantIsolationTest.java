package com.gym.shared;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;

import com.gym.support.TestTokens;
import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@QuarkusTest
class TenantIsolationTest {

  static final UUID GYM_A = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
  static final UUID GYM_B = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000002");

  @Inject AgroalDataSource dataSource;

  void seed() throws SQLException {
    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement()) {
      s.execute(
          "insert into gyms (id, name, slug, timezone, country_code) values "
              + "('"
              + GYM_A
              + "', 'Gym A', 'gym-a', 'UTC', 'US'), "
              + "('"
              + GYM_B
              + "', 'Gym B', 'gym-b', 'UTC', 'US') on conflict do nothing");
      s.execute(
          "do $$ begin if not exists (select 1 from pg_roles where rolname = 'gym_app') then "
              + "create role gym_app nosuperuser nobypassrls; end if; end $$");
      s.execute("grant select on gyms to gym_app");
    }
  }

  private String token(Set<String> roles, List<String> gyms) {
    return TestTokens.forUser("user-1", roles, gyms);
  }

  @Test
  void noTokenIs401InTheProblemFormat() {
    given()
        .when()
        .get("/gyms/" + GYM_A + "/_probe")
        .then()
        .statusCode(401)
        .contentType(containsString("application/problem+json"))
        .body("type", equalTo("https://api.example-gym.app/problems/unauthorized"));
  }

  @Test
  void invalidTokenIs401InTheProblemFormat() {
    given()
        .auth()
        .oauth2("not-a-real-token")
        .when()
        .get("/gyms/" + GYM_A + "/_probe")
        .then()
        .statusCode(401)
        .contentType(containsString("application/problem+json"));
  }

  @Test
  void memberReachesOwnGym() {
    given()
        .auth()
        .oauth2(token(Set.of("trainer"), List.of(GYM_A.toString())))
        .when()
        .get("/gyms/" + GYM_A + "/_probe")
        .then()
        .statusCode(200)
        .body("gym_id", equalTo(GYM_A.toString()));
  }

  @Test
  void otherGymIs404WithAProblemBodyNotForbidden() {
    given()
        .auth()
        .oauth2(token(Set.of("trainer"), List.of(GYM_A.toString())))
        .when()
        .get("/gyms/" + GYM_B + "/_probe")
        .then()
        .statusCode(404)
        .contentType(containsString("application/problem+json"))
        .body("type", equalTo("https://api.example-gym.app/problems/not-found"));
  }

  @Test
  void badGymIdIs400() {
    given()
        .auth()
        .oauth2(token(Set.of("trainer"), List.of(GYM_A.toString())))
        .when()
        .get("/gyms/not-a-uuid/_probe")
        .then()
        .statusCode(400);
  }

  @Test
  void wrongRoleIs403InTheProblemFormat() {
    given()
        .auth()
        .oauth2(token(Set.of("trainer"), List.of(GYM_A.toString())))
        .when()
        .get("/gyms/" + GYM_A + "/_probe/admin-only")
        .then()
        .statusCode(403)
        .contentType(containsString("application/problem+json"))
        .body("type", equalTo("https://api.example-gym.app/problems/forbidden"));
  }

  @Test
  void rightRoleIsAllowed() {
    given()
        .auth()
        .oauth2(token(Set.of("gym_admin"), List.of(GYM_A.toString())))
        .when()
        .get("/gyms/" + GYM_A + "/_probe/admin-only")
        .then()
        .statusCode(200);
  }

  @Test
  void platformAdminReachesAnyGym() {
    given()
        .auth()
        .oauth2(token(Set.of("platform_admin"), List.of()))
        .when()
        .get("/gyms/" + GYM_B + "/_probe")
        .then()
        .statusCode(200);
  }

  @Test
  void databaseRowLevelSecurityShowsOnlyTheRequestsGym() throws SQLException {
    seed();
    given()
        .auth()
        .oauth2(token(Set.of("trainer"), List.of(GYM_A.toString())))
        .when()
        .get("/gyms/" + GYM_A + "/_probe/visible-gyms")
        .then()
        .statusCode(200)
        .body("count", equalTo(1));
  }
}
