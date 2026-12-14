package com.gym.compliance;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.gym.compliance.application.Notifier;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationKind;
import com.gym.support.TestTokens;
import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class NotificationResourceTest {

  @Inject AgroalDataSource dataSource;
  @Inject Notifier notifier;

  UUID gym;
  UUID otherGym;
  UUID ana;
  UUID ben;
  String anaSubject;
  String benSubject;

  @BeforeEach
  void seed() throws SQLException {
    gym = newGym();
    otherGym = newGym();
    anaSubject = "sub-" + UUID.randomUUID();
    benSubject = "sub-" + UUID.randomUUID();
    ana = newUser(anaSubject);
    ben = newUser(benSubject);
  }

  private UUID newGym() throws SQLException {
    UUID id = UUID.randomUUID();
    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement()) {
      s.execute(
          "insert into gyms (id, name, slug, timezone, country_code) values ('"
              + id
              + "', 'G', 'g-"
              + id
              + "', 'UTC', 'US')");
    }
    return id;
  }

  private UUID newUser(String subject) throws SQLException {
    UUID id = UUID.randomUUID();
    try (Connection c = dataSource.getConnection();
        PreparedStatement s =
            c.prepareStatement(
                "insert into users (id, email, full_name, auth_subject) values (?, ?, 'Test', ?)")) {
      s.setObject(1, id);
      s.setString(2, id + "@test.gym");
      s.setString(3, subject);
      s.executeUpdate();
    }
    return id;
  }

  private Notification notify(UUID user, String title) {
    Notification n =
        Notification.draft(
            gym, user, NotificationKind.INJURY_RECORDED, title, "Body of " + title, null, null);
    notifier.notify(n);
    return n;
  }

  private String token(String subject) {
    return TestTokens.forUser(subject, Set.of("trainer"), List.of(gym.toString()));
  }

  @Test
  void listsOnlyMyNotificationsNewestFirstInTheContractFormat() throws Exception {
    notify(ana, "first");
    Thread.sleep(5);
    notify(ana, "second");
    notify(ben, "not mine");

    given()
        .auth()
        .oauth2(token(anaSubject))
        .when()
        .get("/gyms/" + gym + "/notifications")
        .then()
        .statusCode(200)
        .body("data", hasSize(2))
        .body("data[0].title", equalTo("second"))
        .body("data[0].kind", equalTo("injury_recorded"))
        .body("data[0].created_at", notNullValue())
        .body("data[0].read_at", nullValue())
        .body("pagination.has_more", equalTo(false));
  }

  @Test
  void pagesWithACursor() throws Exception {
    notify(ana, "one");
    Thread.sleep(5);
    notify(ana, "two");
    Thread.sleep(5);
    notify(ana, "three");

    String next =
        given()
            .auth()
            .oauth2(token(anaSubject))
            .when()
            .get("/gyms/" + gym + "/notifications?limit=2")
            .then()
            .statusCode(200)
            .body("data", hasSize(2))
            .body("pagination.has_more", equalTo(true))
            .extract()
            .path("pagination.next_cursor");

    given()
        .auth()
        .oauth2(token(anaSubject))
        .when()
        .get("/gyms/" + gym + "/notifications?limit=2&cursor=" + next)
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("data[0].title", equalTo("one"))
        .body("pagination.has_more", equalTo(false));
  }

  @Test
  void aBadLimitIs400() {
    given()
        .auth()
        .oauth2(token(anaSubject))
        .when()
        .get("/gyms/" + gym + "/notifications?limit=0")
        .then()
        .statusCode(400);
  }

  @Test
  void markingReadKeepsTheFirstReadTimeAndFiltersUnread() {
    Notification mine = notify(ana, "read me");
    notify(ana, "still unread");

    String firstRead =
        given()
            .auth()
            .oauth2(token(anaSubject))
            .when()
            .post("/gyms/" + gym + "/notifications/" + mine.id() + "/read")
            .then()
            .statusCode(200)
            .body("read_at", notNullValue())
            .extract()
            .path("read_at");
    String secondRead =
        given()
            .auth()
            .oauth2(token(anaSubject))
            .when()
            .post("/gyms/" + gym + "/notifications/" + mine.id() + "/read")
            .then()
            .statusCode(200)
            .extract()
            .path("read_at");
    assertThat(secondRead).isEqualTo(firstRead);

    given()
        .auth()
        .oauth2(token(anaSubject))
        .when()
        .get("/gyms/" + gym + "/notifications?unread=true")
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("data[0].title", equalTo("still unread"));
  }

  @Test
  void anotherPersonsNotificationIs404() {
    Notification bens = notify(ben, "private");

    given()
        .auth()
        .oauth2(token(anaSubject))
        .when()
        .post("/gyms/" + gym + "/notifications/" + bens.id() + "/read")
        .then()
        .statusCode(404);
  }

  @Test
  void anotherGymIs404() {
    given()
        .auth()
        .oauth2(token(anaSubject))
        .when()
        .get("/gyms/" + otherGym + "/notifications")
        .then()
        .statusCode(404);
  }

  @Test
  void aPersonUnknownToTheServiceIsRefused() {
    given()
        .auth()
        .oauth2(TestTokens.forUser("sub-unknown", Set.of("trainer"), List.of(gym.toString())))
        .when()
        .get("/gyms/" + gym + "/notifications")
        .then()
        .statusCode(403);
  }

  @Test
  void registeringAPhoneIs201ThenAReplayIs200() {
    UUID phone = UUID.randomUUID();
    String body = "{\"platform\":\"ios\",\"token\":\"tok-" + phone + "\"}";

    given()
        .auth()
        .oauth2(token(anaSubject))
        .contentType("application/json")
        .body(body)
        .when()
        .put("/device-tokens/" + phone)
        .then()
        .statusCode(201)
        .body("platform", equalTo("ios"));
    given()
        .auth()
        .oauth2(token(anaSubject))
        .contentType("application/json")
        .body(body)
        .when()
        .put("/device-tokens/" + phone)
        .then()
        .statusCode(200);
  }

  @Test
  void anUnknownPlatformIs422NamingTheField() {
    given()
        .auth()
        .oauth2(token(anaSubject))
        .contentType("application/json")
        .body("{\"platform\":\"windows\",\"token\":\"x\"}")
        .when()
        .put("/device-tokens/" + UUID.randomUUID())
        .then()
        .statusCode(422)
        .contentType(containsString("application/problem+json"))
        .body("errors.field", org.hamcrest.Matchers.hasItem("platform"));
  }

  @Test
  void aPhoneIdOwnedBySomeoneElseIs404() {
    UUID phone = UUID.randomUUID();
    given()
        .auth()
        .oauth2(token(benSubject))
        .contentType("application/json")
        .body("{\"platform\":\"android\",\"token\":\"ben-" + phone + "\"}")
        .when()
        .put("/device-tokens/" + phone)
        .then()
        .statusCode(201);

    given()
        .auth()
        .oauth2(token(anaSubject))
        .contentType("application/json")
        .body("{\"platform\":\"android\",\"token\":\"ana-" + phone + "\"}")
        .when()
        .put("/device-tokens/" + phone)
        .then()
        .statusCode(404);
  }

  @Test
  void aPhoneThatSignsInAsSomeoneElseMovesToThem() throws SQLException {
    String shared = "shared-" + UUID.randomUUID();
    UUID bensId = UUID.randomUUID();
    UUID anasId = UUID.randomUUID();
    given()
        .auth()
        .oauth2(token(benSubject))
        .contentType("application/json")
        .body("{\"platform\":\"ios\",\"token\":\"" + shared + "\"}")
        .when()
        .put("/device-tokens/" + bensId)
        .then()
        .statusCode(201);

    given()
        .auth()
        .oauth2(token(anaSubject))
        .contentType("application/json")
        .body("{\"platform\":\"ios\",\"token\":\"" + shared + "\"}")
        .when()
        .put("/device-tokens/" + anasId)
        .then()
        .statusCode(201);

    try (Connection c = dataSource.getConnection();
        PreparedStatement s =
            c.prepareStatement("select user_id from device_tokens where token = ?")) {
      s.setString(1, shared);
      try (ResultSet rs = s.executeQuery()) {
        assertThat(rs.next()).isTrue();
        assertThat(rs.getObject(1, UUID.class)).isEqualTo(ana);
        assertThat(rs.next()).isFalse();
      }
    }
  }
}
