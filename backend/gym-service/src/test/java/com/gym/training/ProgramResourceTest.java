package com.gym.training;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ProgramResourceTest {

  @Inject TestData data;

  UUID gym;
  Member admin;
  Member coach;
  Member otherCoach;
  Member nutritionist;
  Member client;
  UUID clientId;
  String bench;
  String row;

  @BeforeEach
  void seed() {
    gym = data.gym();
    admin = data.member(gym, "gym_admin");
    coach = data.member(gym, "trainer");
    otherCoach = data.member(gym, "trainer");
    nutritionist = data.member(gym, "nutritionist");
    client = data.member(gym, "client");
    clientId = data.clientProfile(client);
    data.assign(coach, clientId, "trainer");
    bench = exerciseId("Barbell bench press");
    row = exerciseId("Barbell row");
  }

  private String exerciseId(String name) {
    List<Map<String, Object>> rows =
        given()
            .auth()
            .oauth2(coach.token())
            .queryParam("q", name)
            .get("/gyms/" + gym + "/exercises")
            .path("data");
    return (String) rows.get(0).get("id");
  }

  private String base() {
    return "/gyms/" + gym + "/programs";
  }

  private static String line(String exercise, int position, int sets) {
    return "{\"exercise_id\":\""
        + exercise
        + "\",\"position\":"
        + position
        + ",\"sets\":"
        + sets
        + ",\"rep_min\":8,\"rep_max\":12,\"target_rir\":2}";
  }

  private static String day(int dayNo, String label, String... lines) {
    return "{\"day_no\":"
        + dayNo
        + ",\"label\":\""
        + label
        + "\",\"exercises\":["
        + String.join(",", lines)
        + "]}";
  }

  private static String days(String... days) {
    return "[" + String.join(",", days) + "]";
  }

  private String template(String name) {
    return given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"" + name + "\",\"weeks\":4,\"is_template\":true}")
        .post(base())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  private io.restassured.response.Response putDays(Member who, String id, String json) {
    return given()
        .auth()
        .oauth2(who.token())
        .contentType("application/json")
        .body("{\"days\":" + json + "}")
        .put(base() + "/" + id + "/days");
  }

  @Test
  void aTrainerCreatesATemplateWithItsDays() {
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body(
            "{\"name\":\"Push Pull\",\"weeks\":4,\"is_template\":true,\"days\":"
                + days(day(1, "Push A", line(bench, 1, 3)), day(2, "Pull A", line(row, 1, 3)))
                + "}")
        .post(base())
        .then()
        .statusCode(201)
        .header("Location", containsString("/programs/"))
        .body("is_template", equalTo(true))
        .body("client_id", nullValue())
        .body("status", equalTo("draft"))
        .body("days", hasSize(2))
        .body("days[0].label", equalTo("Push A"))
        .body("days[0].exercises[0].exercise_id", equalTo(bench))
        .body("days[0].exercises[0].rep_min", equalTo(8))
        .body("days[0].exercises[0].target_rir", equalTo(2.0f));
  }

  @Test
  void aClientProgramIsNotATemplateAndTemplateAndClientMustAgree() {
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"For Chris\",\"client_id\":\"" + clientId + "\"}")
        .post(base())
        .then()
        .statusCode(201)
        .body("is_template", equalTo(false))
        .body("client_id", equalTo(clientId.toString()));

    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"X\",\"client_id\":\"" + clientId + "\",\"is_template\":true}")
        .post(base())
        .then()
        .statusCode(422);
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"X\",\"is_template\":false}")
        .post(base())
        .then()
        .statusCode(422);
  }

  @Test
  void aTrainerCannotBuildAProgramForSomeoneElsesClient() {
    given()
        .auth()
        .oauth2(otherCoach.token())
        .contentType("application/json")
        .body("{\"name\":\"X\",\"client_id\":\"" + clientId + "\"}")
        .post(base())
        .then()
        .statusCode(404);
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"name\":\"X\",\"client_id\":\"" + clientId + "\"}")
        .post(base())
        .then()
        .statusCode(201);
  }

  @Test
  void aBlankNameOrBadWeeksOrAnUnknownPropertyIsRejected() {
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\" \"}")
        .post(base())
        .then()
        .statusCode(422);
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"X\",\"weeks\":0}")
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("weeks"));
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"X\",\"color\":\"red\"}")
        .post(base())
        .then()
        .statusCode(400);
  }

  @Test
  void eachBadLineIs422NamingTheProblem() {
    String id = template("T");
    String badRange =
        "{\"exercise_id\":\""
            + bench
            + "\",\"position\":1,\"sets\":3,\"rep_min\":12,\"rep_max\":8}";
    String zeroSets = line(bench, 1, 0);
    String unknownExercise = line(UUID.randomUUID().toString(), 1, 3);
    String badRir = line(bench, 1, 3).replace("\"target_rir\":2", "\"target_rir\":9");

    for (String bad : new String[] {badRange, zeroSets, unknownExercise, badRir}) {
      putDays(coach, id, days(day(1, "Push", bad)))
          .then()
          .statusCode(422)
          .body("errors.field", hasItem("days"));
    }
    putDays(coach, id, days(day(1, "Push", line(bench, 1, 3), line(row, 1, 3))))
        .then()
        .statusCode(422);
    putDays(coach, id, days(day(8, "Push"))).then().statusCode(422);
    putDays(coach, id, days(day(1, "A"), day(1, "B"))).then().statusCode(422);
    putDays(coach, id, days(day(1, " "))).then().statusCode(422);
  }

  @Test
  void aDayBeyondTheProgramWeeksIs422() {
    String id = template("T");
    putDays(coach, id, "[{\"week_no\":5,\"day_no\":1,\"label\":\"Late\"}]").then().statusCode(422);
  }

  @Test
  void aRetiredExerciseCannotBeAdded() {
    String id = template("T");
    String retired = UUID.randomUUID().toString();
    data.sql(
        "insert into exercises (id, gym_id, name, is_active) values (?, ?, ?, false)",
        UUID.fromString(retired),
        gym,
        "Old " + retired);

    putDays(coach, id, days(day(1, "Push", line(retired, 1, 3)))).then().statusCode(422);
  }

  @Test
  void replacingTheDaysIsWholeAndIdempotent() {
    String id = template("T");
    String body = days(day(1, "Push A", line(bench, 1, 3)), day(2, "Pull A", line(row, 1, 4)));

    putDays(coach, id, body).then().statusCode(200).body("days", hasSize(2));
    putDays(coach, id, body).then().statusCode(200).body("days", hasSize(2));
    putDays(coach, id, days(day(3, "Legs")))
        .then()
        .statusCode(200)
        .body("days", hasSize(1))
        .body("days[0].label", equalTo("Legs"));
    given()
        .auth()
        .oauth2(coach.token())
        .get(base() + "/" + id)
        .then()
        .body("days", hasSize(1))
        .body("days[0].exercises", hasSize(0));
  }

  @Test
  void weeklyVolumeCountsSecondaryMusclesHalfAndFlagsLowAndHighWithoutBlocking() {
    String id = template("T");
    // bench: chest primary, front delts and triceps secondary. 12 sets: chest 12 (ok), triceps 6
    // (low)
    putDays(coach, id, days(day(1, "Push", line(bench, 1, 6)), day(2, "Push 2", line(bench, 1, 6))))
        .then()
        .statusCode(200)
        .body("weekly_volume.find { it.muscle_code == 'chest' }.sets", equalTo(12.0f))
        .body("weekly_volume.find { it.muscle_code == 'chest' }.status", equalTo("ok"))
        .body("weekly_volume.find { it.muscle_code == 'triceps' }.sets", equalTo(6.0f))
        .body("weekly_volume.find { it.muscle_code == 'triceps' }.status", equalTo("low"))
        .body("weekly_volume.find { it.muscle_code == 'chest' }.week_no", equalTo(1));

    putDays(coach, id, days(day(1, "A", line(bench, 1, 11)), day(2, "B", line(bench, 1, 11))))
        .then()
        .statusCode(200)
        .body("weekly_volume.find { it.muscle_code == 'chest' }.status", equalTo("high"));
  }

  @Test
  void getListAndFilterPrograms() {
    String t = template("Template A");
    String forClient =
        given()
            .auth()
            .oauth2(coach.token())
            .contentType("application/json")
            .body("{\"name\":\"For Chris\",\"client_id\":\"" + clientId + "\"}")
            .post(base())
            .path("id");

    given()
        .auth()
        .oauth2(coach.token())
        .get(base() + "/" + t)
        .then()
        .statusCode(200)
        .body("name", equalTo("Template A"));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("is_template", true)
        .get(base())
        .then()
        .statusCode(200)
        .body("data.id", hasItem(t))
        .body("data.id", not(hasItem(forClient)));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("client_id", clientId)
        .get(base())
        .then()
        .body("data.id", hasItem(forClient))
        .body("data.id", not(hasItem(t)));
    given()
        .auth()
        .oauth2(otherCoach.token())
        .get(base())
        .then()
        .body("data.id", hasItem(t))
        .body("data.id", not(hasItem(forClient)));
    given().auth().oauth2(otherCoach.token()).get(base() + "/" + forClient).then().statusCode(404);
  }

  @Test
  void listPagesNewestFirst() {
    template("One");
    template("Two");
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("limit", 1)
        .get(base())
        .then()
        .body("data", hasSize(1))
        .body("pagination.has_more", equalTo(true))
        .body("pagination.next_cursor", notNullValue());
  }

  @Test
  void aClientSeesOnlyTheirOwnNonDraftPrograms() {
    String draft =
        given()
            .auth()
            .oauth2(coach.token())
            .contentType("application/json")
            .body("{\"name\":\"Draft\",\"client_id\":\"" + clientId + "\"}")
            .post(base())
            .path("id");
    String active =
        given()
            .auth()
            .oauth2(coach.token())
            .contentType("application/json")
            .body("{\"name\":\"Live\",\"client_id\":\"" + clientId + "\",\"status\":\"active\"}")
            .post(base())
            .path("id");
    String t = template("Template");

    given()
        .auth()
        .oauth2(client.token())
        .get(base())
        .then()
        .statusCode(200)
        .body("data.id", hasItem(active))
        .body("data.id", not(hasItem(draft)))
        .body("data.id", not(hasItem(t)));
    given().auth().oauth2(client.token()).get(base() + "/" + active).then().statusCode(200);
    given().auth().oauth2(client.token()).get(base() + "/" + draft).then().statusCode(404);
    given().auth().oauth2(client.token()).get(base() + "/" + t).then().statusCode(404);
    given().auth().oauth2(nutritionist.token()).get(base()).then().statusCode(403);
  }

  @Test
  void updatingRenamesAndArchivesAndKeepsTheRest() {
    String id = template("Old");

    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"New\",\"status\":\"archived\",\"weeks\":8}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("name", equalTo("New"))
        .body("status", equalTo("archived"))
        .body("weeks", equalTo(8));
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"is_template\":false}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"status\":\"live\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(422);
  }

  @Test
  void aFlaggedClientCannotHaveAProgramActivatedUntilCleared() {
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
                    + java.time.Instant.now().minusSeconds(60)
                    + "\",\"signed_name\":\"C\"}")
            .post("/gyms/" + gym + "/clients/" + clientId + "/screenings")
            .path("id");
    String id =
        given()
            .auth()
            .oauth2(coach.token())
            .contentType("application/json")
            .body("{\"name\":\"P\",\"client_id\":\"" + clientId + "\"}")
            .post(base())
            .path("id");

    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"status\":\"active\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("status"));
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"Q\",\"client_id\":\"" + clientId + "\",\"status\":\"active\"}")
        .post(base())
        .then()
        .statusCode(422);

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
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"status\":\"active\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("status", equalTo("active"));
  }

  @Test
  void onlyGymAdminsAndTrainersChangeProgramsAndOtherGymsAreNotFound() {
    String id = template("T");
    for (Member who : new Member[] {nutritionist, client}) {
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body("{\"name\":\"X\",\"is_template\":true}")
          .post(base())
          .then()
          .statusCode(403);
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body("{\"name\":\"X\"}")
          .patch(base() + "/" + id)
          .then()
          .statusCode(403);
      putDays(who, id, "[]").then().statusCode(403);
    }
    Member outsider = data.member(data.gym(), "gym_admin");
    given().auth().oauth2(outsider.token()).get(base() + "/" + id).then().statusCode(404);
    given()
        .auth()
        .oauth2(admin.token())
        .get(base() + "/" + UUID.randomUUID())
        .then()
        .statusCode(404);
  }
}
