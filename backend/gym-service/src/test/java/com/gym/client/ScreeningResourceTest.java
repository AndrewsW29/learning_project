package com.gym.client;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import io.agroal.api.AgroalDataSource;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ScreeningResourceTest {

  @Inject TestData data;
  @Inject AgroalDataSource dataSource;

  UUID gym;
  Member client;
  Member coach;
  Member otherCoach;
  UUID clientId;

  @BeforeEach
  void seed() {
    gym = data.gym();
    client = data.member(gym, "client");
    coach = data.member(gym, "trainer");
    otherCoach = data.member(gym, "trainer");
    clientId = data.clientProfile(client);
    data.assign(coach, clientId, "trainer");
  }

  private String base() {
    return "/gyms/" + gym + "/clients/" + clientId + "/screenings";
  }

  private static String answers(boolean yesToQ4) {
    return "{\"q1_heart_condition\":false,\"q2_chest_pain_activity\":false,\"q3_chest_pain_rest\":false,"
        + "\"q4_dizziness\":"
        + yesToQ4
        + ",\"q5_bone_joint\":false,\"q6_blood_pressure_drug\":false,\"q7_other_reason\":false}";
  }

  private static String body(String answers, String signedAt, String name) {
    return "{\"screening_type\":\"par_q_plus\",\"answers\":"
        + answers
        + (signedAt == null ? "" : ",\"signed_at\":\"" + signedAt + "\"")
        + (name == null ? "" : ",\"signed_name\":\"" + name + "\"")
        + "}";
  }

  private static String signed() {
    return Instant.now().minusSeconds(60).toString();
  }

  private String submit(Member who, String json) {
    return given()
        .auth()
        .oauth2(who.token())
        .contentType("application/json")
        .body(json)
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  @Test
  void allNoIsSavedWithNoClearanceNeededAndTheFullAnswers() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(body(answers(false), signed(), "Chris Client"))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .header("Location", containsString("/screenings/"))
        .body("any_yes", equalTo(false))
        .body("clearance_required", equalTo(false))
        .body("clearance_recorded_at", nullValue())
        .body("signed_name", equalTo("Chris Client"))
        .body("answers.size()", equalTo(7))
        .body("answers.q4_dizziness", equalTo(false));
  }

  @Test
  void anyYesFlagsClearanceButKeepsEveryAnswer() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(body(answers(true), signed(), "Chris Client"))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .body("any_yes", equalTo(true))
        .body("clearance_required", equalTo(true))
        .body("answers.size()", equalTo(7))
        .body("answers.q4_dizziness", equalTo(true))
        .body("answers.q1_heart_condition", equalTo(false));
  }

  @Test
  void aMissingSignatureDateOrNameOrAnswersIs422() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(body(answers(false), null, "Chris"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("signedAt"));
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(body(answers(false), signed(), " "))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("signedName"));
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"signed_at\":\"" + signed() + "\",\"signed_name\":\"Chris\"}")
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("answers"));
  }

  @Test
  void incompleteOrWrongAnswersAre422() {
    String missingOne =
        answers(false).replace("\"q7_other_reason\":false", "\"q7_other_reason\":null");
    String notBoolean =
        answers(false)
            .replace("\"q2_chest_pain_activity\":false", "\"q2_chest_pain_activity\":\"no\"");
    String unknown = answers(false).replace("}", ",\"q99_made_up\":true}");
    for (String bad : new String[] {"{}", missingOne, notBoolean, unknown}) {
      given()
          .auth()
          .oauth2(client.token())
          .contentType("application/json")
          .body(body(bad, signed(), "Chris"))
          .post(base())
          .then()
          .statusCode(422)
          .body("errors.field", hasItem("answers"));
    }
  }

  @Test
  void aSignatureDateInTheFutureIs422() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(body(answers(false), Instant.now().plusSeconds(86_400).toString(), "Chris"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("signed_at"));
  }

  @Test
  void anUnknownScreeningTypeIs422() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(body(answers(false), signed(), "Chris").replace("par_q_plus", "mystery"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("screening_type"));
  }

  @Test
  void anAssignedCoachCanSubmitOnTheClientsBehalfButAnUnassignedOneCannot() {
    submit(coach, body(answers(false), signed(), "Chris Client"));

    given()
        .auth()
        .oauth2(otherCoach.token())
        .contentType("application/json")
        .body(body(answers(false), signed(), "Chris Client"))
        .post(base())
        .then()
        .statusCode(404);
    given().auth().oauth2(otherCoach.token()).when().get(base()).then().statusCode(404);
  }

  @Test
  void anotherClientAndAnotherGymSeeNotFound() {
    Member stranger = data.member(gym, "client");
    data.clientProfile(stranger);
    Member outsider = data.member(data.gym(), "gym_admin");

    given().auth().oauth2(stranger.token()).when().get(base()).then().statusCode(404);
    given()
        .auth()
        .oauth2(stranger.token())
        .contentType("application/json")
        .body(body(answers(false), signed(), "X"))
        .post(base())
        .then()
        .statusCode(404);
    given().auth().oauth2(outsider.token()).when().get(base()).then().statusCode(404);
  }

  @Test
  void listIsNewestFirstAndOneCanBeRead() throws Exception {
    String first = submit(client, body(answers(false), signed(), "Chris"));
    Thread.sleep(5);
    String second = submit(client, body(answers(true), signed(), "Chris"));

    given()
        .auth()
        .oauth2(client.token())
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data", hasSize(2))
        .body("data[0].id", equalTo(second));
    given()
        .auth()
        .oauth2(client.token())
        .when()
        .get(base() + "/" + first)
        .then()
        .statusCode(200)
        .body("id", equalTo(first));
    given()
        .auth()
        .oauth2(client.token())
        .when()
        .get(base() + "/" + UUID.randomUUID())
        .then()
        .statusCode(404);
  }

  @Test
  void aScreeningOfAnotherClientIs404() {
    Member other = data.member(gym, "client");
    UUID otherId = data.clientProfile(other);
    String id =
        given()
            .auth()
            .oauth2(other.token())
            .contentType("application/json")
            .body(body(answers(false), signed(), "Other"))
            .post("/gyms/" + gym + "/clients/" + otherId + "/screenings")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given().auth().oauth2(client.token()).when().get(base() + "/" + id).then().statusCode(404);
  }

  @Test
  void aStaffReadIsAuditedButTheClientsOwnIsNot() throws Exception {
    given().auth().oauth2(client.token()).when().get(base()).then().statusCode(200);
    assertThat(auditRows("client.screenings.read")).isZero();

    given().auth().oauth2(coach.token()).when().get(base()).then().statusCode(200);
    assertThat(auditRows("client.screenings.read")).isEqualTo(1);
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
