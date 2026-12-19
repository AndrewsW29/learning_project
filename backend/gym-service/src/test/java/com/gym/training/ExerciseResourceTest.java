package com.gym.training;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ExerciseResourceTest {

  @Inject TestData data;
  @Inject AgroalDataSource dataSource;

  UUID gym;
  Member trainer;
  Member admin;
  Member nutritionist;
  Member client;
  int chest;
  int triceps;
  int barbell;

  @BeforeEach
  void seed() {
    gym = data.gym();
    trainer = data.member(gym, "trainer");
    admin = data.member(gym, "gym_admin");
    nutritionist = data.member(gym, "nutritionist");
    client = data.member(gym, "client");
    chest = idOf("/muscles", "chest");
    triceps = idOf("/muscles", "triceps");
    barbell = idOf("/equipment", "barbell");
  }

  private int idOf(String path, String code) {
    List<Map<String, Object>> rows =
        given().auth().oauth2(trainer.token()).queryParam("limit", 100).get(path).path("data");
    return (int)
        rows.stream().filter(r -> code.equals(r.get("code"))).findFirst().orElseThrow().get("id");
  }

  private String base() {
    return "/gyms/" + gym + "/exercises";
  }

  private String body(String name) {
    return "{\"name\":\""
        + name
        + "\",\"category\":\"strength\",\"movement_pattern\":\"push\",\"muscles\":[{\"muscle_id\":"
        + chest
        + ",\"role\":\"primary\"},{\"muscle_id\":"
        + triceps
        + ",\"role\":\"secondary\"}],\"equipment_ids\":["
        + barbell
        + "],\"contraindications\":[{\"body_region\":\"shoulder\",\"note\":\"Avoid when impinged\"}]}";
  }

  private static String unique() {
    return "Press " + UUID.randomUUID().toString().substring(0, 8);
  }

  private String create(String name) {
    return given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(name))
        .post(base())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  private String platformId(String name) {
    List<Map<String, Object>> rows =
        given().auth().oauth2(trainer.token()).queryParam("q", name).get(base()).path("data");
    return (String) rows.get(0).get("id");
  }

  private io.restassured.response.Response patch(Member who, String id, String json) {
    return given()
        .auth()
        .oauth2(who.token())
        .contentType("application/json")
        .body(json)
        .patch(base() + "/" + id);
  }

  @Test
  void aTrainerCreatesAGymExerciseWithDefaults() {
    String name = unique();

    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(name))
        .post(base())
        .then()
        .statusCode(201)
        .header("Location", containsString("/exercises/"))
        .body("name", equalTo(name))
        .body("gym_id", equalTo(gym.toString()))
        .body("logging_type", equalTo("weight_reps"))
        .body("difficulty", equalTo("beginner"))
        .body("is_active", equalTo(true))
        .body("cloned_from", nullValue())
        .body("muscles", hasSize(2))
        .body("muscles.role", hasItem("primary"))
        .body("equipment_ids", hasItem(barbell))
        .body("contraindications[0].body_region", equalTo("shoulder"));
  }

  @Test
  void aGymCanReuseAPlatformNameButNotItsOwn() {
    create("Barbell bench press");
    String name = unique();
    create(name);

    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(name.toUpperCase()))
        .post(base())
        .then()
        .statusCode(409)
        .contentType(containsString("application/problem+json"));
  }

  @Test
  void aMissingPrimaryMuscleOrBadReferenceIs422() {
    String noMuscles = "{\"name\":\"" + unique() + "\"}";
    String secondaryOnly =
        "{\"name\":\""
            + unique()
            + "\",\"muscles\":[{\"muscle_id\":"
            + chest
            + ",\"role\":\"secondary\"}]}";
    String unknownMuscle =
        "{\"name\":\"" + unique() + "\",\"muscles\":[{\"muscle_id\":9999,\"role\":\"primary\"}]}";
    String twice =
        "{\"name\":\""
            + unique()
            + "\",\"muscles\":[{\"muscle_id\":"
            + chest
            + ",\"role\":\"primary\"},{\"muscle_id\":"
            + chest
            + ",\"role\":\"secondary\"}]}";
    for (String bad : new String[] {noMuscles, secondaryOnly, unknownMuscle, twice}) {
      given()
          .auth()
          .oauth2(trainer.token())
          .contentType("application/json")
          .body(bad)
          .post(base())
          .then()
          .statusCode(422)
          .body("errors.field", hasItem("muscles"));
    }
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(unique()).replace("[" + barbell + "]", "[9999]"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("equipment_ids"));
  }

  @Test
  void badFieldsAre422NamingTheField() {
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(unique()).replace("\"strength\"", "\"dance\""))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("category"));
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(unique()).replace("\"shoulder\"", "\"toe\""))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("contraindications"));
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(" "))
        .post(base())
        .then()
        .statusCode(422);
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(body(unique()).replace("\"name\"", "\"video_url\":\"ftp://x\",\"name\""))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("video_url"));
  }

  @Test
  void onlyAGymAdminOrTrainerCanChangeTheLibrary() {
    String id = create(unique());
    for (Member who : new Member[] {nutritionist, client}) {
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body(body(unique()))
          .post(base())
          .then()
          .statusCode(403);
      patch(who, id, "{\"difficulty\":\"advanced\"}").then().statusCode(403);
      given().auth().oauth2(who.token()).delete(base() + "/" + id).then().statusCode(403);
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body("{}")
          .post(base() + "/" + id + "/clone")
          .then()
          .statusCode(403);
    }
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(body(unique()))
        .post(base())
        .then()
        .statusCode(201);
  }

  @Test
  void anyRoleCanReadOneExerciseButNotAnotherGymsOne() {
    String own = create(unique());
    UUID otherGym = data.gym();
    UUID foreign = UUID.randomUUID();
    data.sql(
        "insert into exercises (id, gym_id, name) values (?, ?, ?)", foreign, otherGym, unique());

    given()
        .auth()
        .oauth2(client.token())
        .get(base() + "/" + own)
        .then()
        .statusCode(200)
        .body("id", equalTo(own));
    given()
        .auth()
        .oauth2(client.token())
        .get(base() + "/" + platformId("Barbell bench press"))
        .then()
        .statusCode(200)
        .body("gym_id", nullValue());
    given().auth().oauth2(trainer.token()).get(base() + "/" + foreign).then().statusCode(404);
    given()
        .auth()
        .oauth2(trainer.token())
        .get(base() + "/" + UUID.randomUUID())
        .then()
        .statusCode(404);
  }

  @Test
  void updatingChangesFieldsAndReplacesTheListsThatAreSent() {
    String id = create(unique());

    patch(
            trainer,
            id,
            "{\"difficulty\":\"advanced\",\"instructions\":\"Brace.\",\"muscles\":[{\"muscle_id\":"
                + triceps
                + ",\"role\":\"primary\"}],\"contraindications\":[]}")
        .then()
        .statusCode(200)
        .body("difficulty", equalTo("advanced"))
        .body("instructions", equalTo("Brace."))
        .body("muscles", hasSize(1))
        .body("muscles[0].muscle_id", equalTo(triceps))
        .body("contraindications", hasSize(0))
        .body("equipment_ids", hasItem(barbell));

    patch(trainer, id, "{\"instructions\":null}")
        .then()
        .statusCode(200)
        .body("instructions", nullValue());
  }

  @Test
  void badUpdatesAreRejected() {
    String id = create(unique());

    patch(trainer, id, "{}").then().statusCode(400);
    patch(trainer, id, "{\"gym_id\":\"" + gym + "\"}").then().statusCode(400);
    patch(trainer, id, "{\"muscles\":[]}")
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("muscles"));
    patch(trainer, id, "{\"name\":\" \"}").then().statusCode(422);
    patch(trainer, id, "{\"logging_type\":\"telepathy\"}").then().statusCode(422);
    String taken = unique();
    create(taken);
    patch(trainer, id, "{\"name\":\"" + taken + "\"}").then().statusCode(409);
  }

  @Test
  void platformExercisesAreReadOnlyAndOtherGymsAreNotFound() {
    String platform = platformId("Barbell bench press");
    UUID foreign = UUID.randomUUID();
    data.sql(
        "insert into exercises (id, gym_id, name) values (?, ?, ?)", foreign, data.gym(), unique());

    patch(trainer, platform, "{\"difficulty\":\"advanced\"}").then().statusCode(403);
    given().auth().oauth2(trainer.token()).delete(base() + "/" + platform).then().statusCode(403);
    patch(trainer, foreign.toString(), "{\"difficulty\":\"advanced\"}").then().statusCode(404);
    given().auth().oauth2(trainer.token()).delete(base() + "/" + foreign).then().statusCode(404);
  }

  @Test
  void retiringHidesTheExerciseButKeepsTheRowAndItsHistory() throws Exception {
    String id = create(unique());

    given().auth().oauth2(trainer.token()).delete(base() + "/" + id).then().statusCode(204);

    given()
        .auth()
        .oauth2(trainer.token())
        .queryParam("limit", 100)
        .get(base())
        .then()
        .body("data.id", not(hasItem(id)));
    given()
        .auth()
        .oauth2(trainer.token())
        .get(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("is_active", equalTo(false));
    assertThat(rows("select count(*) from exercises where id = '" + id + "'")).isEqualTo(1);
    assertThat(rows("select count(*) from exercise_muscles where exercise_id = '" + id + "'"))
        .isEqualTo(2);
  }

  @Test
  void clonesAPlatformExerciseIntoTheGymWithItsLinks() {
    String platform = platformId("Barbell bench press");

    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{}")
        .post(base() + "/" + platform + "/clone")
        .then()
        .statusCode(201)
        .header("Location", containsString("/exercises/"))
        .body("name", equalTo("Barbell bench press (copy)"))
        .body("gym_id", equalTo(gym.toString()))
        .body("cloned_from", equalTo(platform))
        .body("muscles.role", hasItem("primary"))
        .body("contraindications.body_region", hasItem("shoulder"))
        .body("id", notNullValue());
  }

  @Test
  void aCloneCanBeNamedAndTheNameMustBeFree() {
    String own = create(unique());
    String name = unique();

    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{\"name\":\"" + name + "\"}")
        .post(base() + "/" + own + "/clone")
        .then()
        .statusCode(201)
        .body("name", equalTo(name))
        .body("cloned_from", equalTo(own));
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{\"name\":\"" + name + "\"}")
        .post(base() + "/" + own + "/clone")
        .then()
        .statusCode(409);
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{\"name\":\" \"}")
        .post(base() + "/" + own + "/clone")
        .then()
        .statusCode(422);
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{}")
        .post(base() + "/" + UUID.randomUUID() + "/clone")
        .then()
        .statusCode(404);
  }

  private int rows(String sql) throws Exception {
    try (Connection c = dataSource.getConnection();
        Statement s = c.createStatement();
        ResultSet rs = s.executeQuery(sql)) {
      rs.next();
      return rs.getInt(1);
    }
  }
}
