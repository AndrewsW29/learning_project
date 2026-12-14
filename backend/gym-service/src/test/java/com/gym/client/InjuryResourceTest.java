package com.gym.client;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class InjuryResourceTest {

  @Inject TestData data;
  @Inject AgroalDataSource dataSource;

  UUID gym;
  Member client;
  Member coach;
  Member otherCoach;
  Member admin;
  UUID clientId;

  @BeforeEach
  void seed() {
    gym = data.gym();
    client = data.member(gym, "client");
    coach = data.member(gym, "trainer");
    otherCoach = data.member(gym, "trainer");
    admin = data.member(gym, "gym_admin");
    clientId = data.clientProfile(client);
    data.assign(coach, clientId, "trainer");
  }

  private String base() {
    return "/gyms/" + gym + "/clients/" + clientId + "/injuries";
  }

  private static final String SHOULDER =
      "{\"body_region\":\"shoulder\",\"side\":\"left\",\"status\":\"recovering\",\"notes\":\"avoid overhead load\"}";

  @Test
  void aClientRecordsAnInjuryAndTheirCoachIsNotified() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(SHOULDER)
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .body("body_region", equalTo("shoulder"))
        .body("side", equalTo("left"))
        .body("status", equalTo("recovering"))
        .body("resolved_on", nullValue())
        .body("client_id", equalTo(clientId.toString()))
        .body("created_at", notNullValue());

    given()
        .auth()
        .oauth2(coach.token())
        .when()
        .get("/gyms/" + gym + "/notifications")
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("data[0].kind", equalTo("injury_recorded"))
        .body("data[0].body", containsString("shoulder"));
  }

  @Test
  void anUnknownBodyPartIs422() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"body_region\":\"toe\"}")
        .when()
        .post(base())
        .then()
        .statusCode(422)
        .contentType(containsString("application/problem+json"));
  }

  @Test
  void aMissingBodyPartIs422NamingTheField() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"side\":\"left\"}")
        .when()
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", org.hamcrest.Matchers.hasItem("bodyRegion"));
  }

  @Test
  void resolvingAnInjuryStampsTheDateAndKeepsTheRest() {
    String id =
        given()
            .auth()
            .oauth2(client.token())
            .contentType("application/json")
            .body(SHOULDER)
            .when()
            .post(base())
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"status\":\"resolved\"}")
        .when()
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("status", equalTo("resolved"))
        .body("resolved_on", equalTo(LocalDate.now(java.time.ZoneOffset.UTC).toString()))
        .body("notes", equalTo("avoid overhead load"));
  }

  @Test
  void listsInjuriesNewestFirstForTheClient() throws Exception {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"body_region\":\"knee\"}")
        .when()
        .post(base())
        .then()
        .statusCode(201);
    Thread.sleep(5);
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(SHOULDER)
        .when()
        .post(base())
        .then()
        .statusCode(201);

    given()
        .auth()
        .oauth2(client.token())
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data", hasSize(2))
        .body("data[0].body_region", equalTo("shoulder"));
  }

  @Test
  void anUnassignedTrainerCannotSeeTheClient() {
    given().auth().oauth2(otherCoach.token()).when().get(base()).then().statusCode(404);
    given()
        .auth()
        .oauth2(otherCoach.token())
        .contentType("application/json")
        .body(SHOULDER)
        .when()
        .post(base())
        .then()
        .statusCode(404);
  }

  @Test
  void anotherClientCannotSeeThem() {
    Member stranger = data.member(gym, "client");
    data.clientProfile(stranger);

    given().auth().oauth2(stranger.token()).when().get(base()).then().statusCode(404);
  }

  @Test
  void aGymAdminCanSeeAnyClientOfTheirGym() {
    given().auth().oauth2(admin.token()).when().get(base()).then().statusCode(200);
  }

  @Test
  void anotherGymIs404() {
    UUID otherGym = data.gym();
    Member outsider = data.member(otherGym, "trainer");

    given().auth().oauth2(outsider.token()).when().get(base()).then().statusCode(404);
  }

  @Test
  void anInjuryIdOfAnotherClientIs404() {
    UUID other = data.clientProfile(data.member(gym, "client"));
    String id =
        given()
            .auth()
            .oauth2(admin.token())
            .contentType("application/json")
            .body(SHOULDER)
            .when()
            .post("/gyms/" + gym + "/clients/" + other + "/injuries")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"status\":\"resolved\"}")
        .when()
        .patch(base() + "/" + id)
        .then()
        .statusCode(404);
  }

  @Test
  void aStaffReadIsAuditedButTheClientReadingTheirOwnIsNot() throws Exception {
    given().auth().oauth2(client.token()).when().get(base()).then().statusCode(200);
    assertThat(auditRows("client.injuries.read")).isZero();

    given().auth().oauth2(coach.token()).when().get(base()).then().statusCode(200);
    assertThat(auditRows("client.injuries.read")).isEqualTo(1);
  }

  private int auditRows(String action) throws Exception {
    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement();
        ResultSet rs =
            s.executeQuery(
                "select count(*) from audit_log where action = '"
                    + action
                    + "' and client_id = '"
                    + clientId
                    + "'")) {
      rs.next();
      return rs.getInt(1);
    }
  }
}
