package com.gym.shared;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.util.Map;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(RowLevelSecurityReadinessTest.RequireSafeRole.class)
class RowLevelSecurityReadinessTest {

  /** Turns the production rule on; the test database user is a superuser, so it must fail. */
  public static class RequireSafeRole implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of("gym.security.require-non-owner-db-role", "true");
    }
  }

  @Test
  void notReadyWhenTheServiceConnectsAsASuperuser() {
    given()
        .basePath("")
        .when()
        .get("/q/health/ready")
        .then()
        .statusCode(503)
        .body("status", equalTo("DOWN"))
        .body("checks.name", hasItem("Database role isolates tenants"));
  }
}
