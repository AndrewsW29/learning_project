package com.gym.training;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.greaterThan;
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
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class TodayResourceTest {

  @Inject TestData data;
  @Inject AgroalDataSource dataSource;

  UUID gym;
  Member client;
  Member coach;
  Member otherCoach;
  Member admin;
  UUID clientId;
  String bench;
  String row;

  @BeforeEach
  void seed() {
    gym = data.gym();
    client = data.member(gym, "client");
    coach = data.member(gym, "trainer");
    otherCoach = data.member(gym, "trainer");
    admin = data.member(gym, "gym_admin");
    clientId = data.clientProfile(client);
    data.assign(coach, clientId, "trainer");
    List<Map<String, Object>> a =
        given()
            .auth()
            .oauth2(coach.token())
            .queryParam("q", "Barbell bench press")
            .get("/gyms/" + gym + "/exercises")
            .path("data");
    bench = (String) a.get(0).get("id");
    List<Map<String, Object>> b =
        given()
            .auth()
            .oauth2(coach.token())
            .queryParam("q", "Barbell row")
            .get("/gyms/" + gym + "/exercises")
            .path("data");
    row = (String) b.get(0).get("id");
  }

  private String today() {
    return "/gyms/" + gym + "/clients/" + clientId + "/today";
  }

  private static String line(String exercise, int position, int sets) {
    return "{\"exercise_id\":\""
        + exercise
        + "\",\"position\":"
        + position
        + ",\"sets\":"
        + sets
        + ",\"rest_sec\":90}";
  }

  /**
   * An active program for the client: Push (2 exercises) then Pull (1). Returns the day ids [push,
   * pull].
   */
  private List<String> activeProgram(String status) {
    var created =
        given()
            .auth()
            .oauth2(coach.token())
            .contentType("application/json")
            .body(
                "{\"name\":\"Push Pull\",\"client_id\":\""
                    + clientId
                    + "\",\"status\":\""
                    + status
                    + "\",\"days\":[{\"day_no\":1,\"label\":\"Push A\",\"exercises\":["
                    + line(bench, 1, 4)
                    + ","
                    + line(row, 2, 3)
                    + "]},{\"day_no\":3,\"label\":\"Pull A\",\"exercises\":["
                    + line(row, 1, 4)
                    + "]}]}")
            .post("/gyms/" + gym + "/programs")
            .then()
            .statusCode(201)
            .extract();
    return created.path("days.id");
  }

  private void session(String dayId, Instant startedAt) {
    data.sql(
        "insert into workout_sessions (id, gym_id, client_id, program_day_id, started_at, ended_at) values (?, ?, ?, ?, ?, ?)",
        UUID.randomUUID(),
        gym,
        clientId,
        UUID.fromString(dayId),
        java.sql.Timestamp.from(startedAt),
        java.sql.Timestamp.from(startedAt.plusSeconds(3600)));
  }

  private static Instant thisMonday() {
    return Instant.now()
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant();
  }

  @Test
  void withNoActiveProgramTheAppGetsAnEmptyPlan() {
    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .statusCode(200)
        .body("client_id", equalTo(clientId.toString()))
        .body("program", nullValue())
        .body("next_day", nullValue())
        .body("blocked_by_clearance", equalTo(false))
        .body("workouts_this_week.done", equalTo(0))
        .body("workouts_this_week.planned", equalTo(0));
  }

  @Test
  void aDraftOrArchivedProgramDoesNotCount() {
    activeProgram("draft");
    String archived =
        given()
            .auth()
            .oauth2(coach.token())
            .get("/gyms/" + gym + "/programs?client_id=" + clientId)
            .path("data[0].id");
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"status\":\"archived\"}")
        .patch("/gyms/" + gym + "/programs/" + archived);

    given().auth().oauth2(client.token()).get(today()).then().body("program", nullValue());
  }

  @Test
  void theNextPlannedDayShowsItsNameExerciseCountAndTime() {
    activeProgram("active");

    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .statusCode(200)
        .body("program.name", equalTo("Push Pull"))
        .body("next_day.label", equalTo("Push A"))
        .body("next_day.exercise_count", equalTo(2))
        .body("next_day.estimated_minutes", greaterThan(0))
        .body("next_day.program_day_id", notNullValue())
        .body("workouts_this_week.planned", equalTo(2));
  }

  @Test
  void theNextDayFollowsTheLastWorkoutAndWrapsAround() {
    List<String> days = activeProgram("active");

    session(days.get(0), thisMonday().plusSeconds(3600));
    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .body("next_day.label", equalTo("Pull A"))
        .body("workouts_this_week.done", equalTo(1));

    session(days.get(1), thisMonday().plusSeconds(7200));
    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .body("next_day.label", equalTo("Push A"))
        .body("workouts_this_week.done", equalTo(2));
  }

  @Test
  void workoutsFromEarlierWeeksAreNotCountedButStillDecideWhatIsNext() {
    List<String> days = activeProgram("active");
    session(days.get(0), thisMonday().minusSeconds(3L * 86_400));

    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .body("workouts_this_week.done", equalTo(0))
        .body("next_day.label", equalTo("Pull A"));
  }

  @Test
  void aFlaggedClientIsBlockedUntilClearanceIsRecorded() {
    activeProgram("active");
    String answers =
        "{\"q1_heart_condition\":true,\"q2_chest_pain_activity\":false,\"q3_chest_pain_rest\":false,"
            + "\"q4_dizziness\":false,\"q5_bone_joint\":false,\"q6_blood_pressure_drug\":false,\"q7_other_reason\":false}";
    String screening =
        given()
            .auth()
            .oauth2(client.token())
            .contentType("application/json")
            .body(
                "{\"answers\":"
                    + answers
                    + ",\"signed_at\":\""
                    + Instant.now().minusSeconds(60)
                    + "\",\"signed_name\":\"C\"}")
            .post("/gyms/" + gym + "/clients/" + clientId + "/screenings")
            .path("id");

    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .body("blocked_by_clearance", equalTo(true))
        .body("program.name", equalTo("Push Pull"));

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"clearance_note\":\"Dr Lee\"}")
        .post("/gyms/" + gym + "/clients/" + clientId + "/screenings/" + screening + "/clearance")
        .then()
        .statusCode(200);
    given()
        .auth()
        .oauth2(client.token())
        .get(today())
        .then()
        .body("blocked_by_clearance", equalTo(false));
  }

  @Test
  void aStaffReadIsAuditedButTheClientsOwnIsNot() throws Exception {
    given().auth().oauth2(client.token()).get(today()).then().statusCode(200);
    assertThat(auditRows("client.today.read")).isZero();

    given().auth().oauth2(coach.token()).get(today()).then().statusCode(200);
    assertThat(auditRows("client.today.read")).isEqualTo(1);
  }

  @Test
  void anotherClientAnUnassignedTrainerAndAnotherGymAreNotFound() {
    Member stranger = data.member(gym, "client");
    data.clientProfile(stranger);
    Member outsider = data.member(data.gym(), "gym_admin");

    given().auth().oauth2(stranger.token()).get(today()).then().statusCode(404);
    given().auth().oauth2(otherCoach.token()).get(today()).then().statusCode(404);
    given().auth().oauth2(outsider.token()).get(today()).then().statusCode(404);
    given().get(today()).then().statusCode(401);
    given().auth().oauth2(admin.token()).get(today()).then().statusCode(200);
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
