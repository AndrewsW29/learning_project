package com.gym.shared;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.notNullValue;

import com.gym.support.TestTokens;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(RateLimitTest.ThreeRequests.class)
class RateLimitTest {

  /** Allows only 3 requests per minute so the limit is easy to hit. */
  public static class ThreeRequests implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of("gym.rate-limit.requests", "3", "gym.rate-limit.window-seconds", "60");
    }
  }

  @Test
  void fourthRequestGets429WithRetryAfterAndRateLimitHeaders() {
    String token = TestTokens.forUser("limited-user", Set.of("platform_admin"), List.of());
    String gym = "cccccccc-0000-0000-0000-000000000003";

    for (int i = 0; i < 3; i++) {
      given()
          .auth()
          .oauth2(token)
          .when()
          .get("/gyms/" + gym + "/_probe")
          .then()
          .statusCode(200)
          .header("X-RateLimit-Limit", equalTo("3"));
    }

    given()
        .auth()
        .oauth2(token)
        .when()
        .get("/gyms/" + gym + "/_probe")
        .then()
        .statusCode(429)
        .header("Retry-After", notNullValue())
        .contentType(containsString("application/problem+json"))
        .body("type", equalTo("https://api.example-gym.app/problems/rate-limited"));
  }
}
