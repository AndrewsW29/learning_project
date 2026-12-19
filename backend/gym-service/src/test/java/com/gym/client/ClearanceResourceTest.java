package com.gym.client;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.notNullValue;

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
class ClearanceResourceTest {

  @Inject TestData data;
  @Inject AgroalDataSource dataSource;

  UUID gym;
  Member client;
  Member admin;
  Member coach;
  Member otherCoach;
  Member nutritionist;
  UUID clientId;

  @BeforeEach
  void seed() {
    gym = data.gym();
    client = data.member(gym, "client");
    admin = data.member(gym, "gym_admin");
    coach = data.member(gym, "trainer");
    otherCoach = data.member(gym, "trainer");
    nutritionist = data.member(gym, "nutritionist");
    clientId = data.clientProfile(client);
    data.assign(coach, clientId, "trainer");
    data.assign(nutritionist, clientId, "nutritionist");
  }

  private String screenings() {
    return "/gyms/" + gym + "/clients/" + clientId + "/screenings";
  }

  private String submit(boolean anyYes) {
    String answers =
        "{\"q1_heart_condition\":false,\"q2_chest_pain_activity\":false,\"q3_chest_pain_rest\":false,"
            + "\"q4_dizziness\":"
            + anyYes
            + ",\"q5_bone_joint\":false,\"q6_blood_pressure_drug\":false,\"q7_other_reason\":false}";
    return given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body(
            "{\"answers\":"
                + answers
                + ",\"signed_at\":\""
                + Instant.now().minusSeconds(60)
                + "\",\"signed_name\":\"Chris\"}")
        .post(screenings())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  private static String note(String text) {
    return "{\"clearance_note\":\"" + text + "\"}";
  }

  private io.restassured.response.Response clear(Member who, String screeningId, String json) {
    return given()
        .auth()
        .oauth2(who.token())
        .contentType("application/json")
        .body(json)
        .post(screenings() + "/" + screeningId + "/clearance");
  }

  @Test
  void anAssignedTrainerRecordsClearanceAndTheFlagGoesAway() throws Exception {
    String id = submit(true);

    clear(coach, id, note("Dr Lee cleared Chris on 2026-12-18"))
        .then()
        .statusCode(200)
        .body("clearance_required", equalTo(true))
        .body("clearance_recorded_at", notNullValue())
        .body("clearance_note", equalTo("Dr Lee cleared Chris on 2026-12-18"));

    given()
        .auth()
        .oauth2(client.token())
        .get(screenings() + "/" + id)
        .then()
        .body("clearance_recorded_at", notNullValue());
    assertThat(auditRows("client.clearance.recorded")).isEqualTo(1);
  }

  @Test
  void aGymAdminCanRecordItToo() {
    String id = submit(true);

    clear(admin, id, note("Dr Lee")).then().statusCode(200);
  }

  @Test
  void aSecondClearanceOrOneForACleanScreeningIs409() {
    String flagged = submit(true);
    clear(coach, flagged, note("Dr Lee")).then().statusCode(200);
    clear(coach, flagged, note("Again")).then().statusCode(409);

    String clean = submit(false);
    clear(coach, clean, note("Not needed")).then().statusCode(409);
  }

  @Test
  void missingClearanceDetailsAre422() {
    String id = submit(true);

    clear(coach, id, "{}").then().statusCode(422).body("errors.field", hasItem("clearanceNote"));
    clear(coach, id, note(" ")).then().statusCode(422);
    clear(
            coach,
            id,
            "{\"clearance_note\":\"Dr\",\"clearance_recorded_at\":\"2999-01-01T00:00:00Z\"}")
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("clearance_recorded_at"));
  }

  @Test
  void aClearanceDateCanBeGivenInThePast() {
    String id = submit(true);

    clear(
            coach,
            id,
            "{\"clearance_note\":\"Dr Lee\",\"clearance_recorded_at\":\"2026-12-18T09:00:00Z\"}")
        .then()
        .statusCode(200)
        .body("clearance_recorded_at", equalTo("2026-12-18T09:00:00Z"));
  }

  @Test
  void aNutritionistAndAClientCannotRecordIt() {
    String id = submit(true);

    clear(nutritionist, id, note("x")).then().statusCode(403);
    clear(client, id, note("x")).then().statusCode(403);
  }

  @Test
  void anUnassignedTrainerAndAnotherGymAreNotFound() {
    String id = submit(true);
    Member outsider = data.member(data.gym(), "gym_admin");

    clear(otherCoach, id, note("x")).then().statusCode(404);
    clear(outsider, id, note("x")).then().statusCode(404);
    clear(coach, UUID.randomUUID().toString(), note("x")).then().statusCode(404);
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
