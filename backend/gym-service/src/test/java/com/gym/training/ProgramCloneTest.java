package com.gym.training;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ProgramCloneTest {

  @Inject TestData data;

  UUID gym;
  Member admin;
  Member coach;
  Member otherCoach;
  Member nutritionist;
  Member client;
  UUID clientId;
  String template;
  String bench;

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
    List<Map<String, Object>> rows =
        given()
            .auth()
            .oauth2(coach.token())
            .queryParam("q", "Barbell bench press")
            .get("/gyms/" + gym + "/exercises")
            .path("data");
    bench = (String) rows.get(0).get("id");
    template =
        given()
            .auth()
            .oauth2(coach.token())
            .contentType("application/json")
            .body(
                "{\"name\":\"Push Pull\",\"weeks\":4,\"is_template\":true,\"days\":[{\"day_no\":1,\"label\":\"Push\","
                    + "\"exercises\":[{\"exercise_id\":\""
                    + bench
                    + "\",\"position\":1,\"sets\":3,\"rep_min\":8,\"rep_max\":12}]}]}")
            .post(base())
            .path("id");
  }

  private String base() {
    return "/gyms/" + gym + "/programs";
  }

  private io.restassured.response.Response clone(Member who, String id, String json) {
    return given()
        .auth()
        .oauth2(who.token())
        .contentType("application/json")
        .body(json)
        .post(base() + "/" + id + "/clone");
  }

  private String forClient(UUID id) {
    return "{\"client_id\":\"" + id + "\"}";
  }

  @Test
  void aTemplateIsCopiedForAClientAsADraftWithItsDays() {
    clone(coach, template, forClient(clientId))
        .then()
        .statusCode(201)
        .header("Location", containsString("/programs/"))
        .body("client_id", equalTo(clientId.toString()))
        .body("is_template", equalTo(false))
        .body("status", equalTo("draft"))
        .body("cloned_from", equalTo(template))
        .body("name", equalTo("Push Pull"))
        .body("weeks", equalTo(4))
        .body("days", hasSize(1))
        .body("days[0].exercises[0].exercise_id", equalTo(bench))
        .body("days[0].exercises[0].sets", equalTo(3));
  }

  @Test
  void editingTheCopyNeverChangesTheTemplate() {
    String copy = clone(coach, template, forClient(clientId)).path("id");

    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"days\":[{\"day_no\":2,\"label\":\"Legs\"}]}")
        .put(base() + "/" + copy + "/days")
        .then()
        .statusCode(200);
    given()
        .auth()
        .oauth2(coach.token())
        .contentType("application/json")
        .body("{\"name\":\"Renamed\"}")
        .patch(base() + "/" + copy)
        .then()
        .statusCode(200);

    given()
        .auth()
        .oauth2(coach.token())
        .get(base() + "/" + template)
        .then()
        .statusCode(200)
        .body("name", equalTo("Push Pull"))
        .body("days", hasSize(1))
        .body("days[0].label", equalTo("Push"));
  }

  @Test
  void aCopyCanBeNamedAndTheBlankNameIs422() {
    clone(coach, template, "{\"client_id\":\"" + clientId + "\",\"name\":\"Chris block 1\"}")
        .then()
        .statusCode(201)
        .body("name", equalTo("Chris block 1"));
    clone(coach, template, "{\"client_id\":\"" + clientId + "\",\"name\":\" \"}")
        .then()
        .statusCode(422);
  }

  @Test
  void aClientProgramBecomesATemplateAndATemplateCanBeDuplicated() {
    String copy = clone(coach, template, forClient(clientId)).path("id");

    clone(coach, copy, "{}")
        .then()
        .statusCode(201)
        .body("is_template", equalTo(true))
        .body("client_id", nullValue())
        .body("cloned_from", equalTo(copy));
    clone(coach, template, "{}").then().statusCode(201).body("is_template", equalTo(true));
  }

  @Test
  void aFlaggedClientCannotGetAProgramUntilCleared() {
    String answers =
        "{\"q1_heart_condition\":false,\"q2_chest_pain_activity\":true,\"q3_chest_pain_rest\":false,"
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

    clone(coach, template, forClient(clientId))
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("client_id"));

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"clearance_note\":\"Dr Lee\"}")
        .post("/gyms/" + gym + "/clients/" + clientId + "/screenings/" + screening + "/clearance")
        .then()
        .statusCode(200);
    clone(coach, template, forClient(clientId)).then().statusCode(201);
  }

  @Test
  void aClientOfAnotherGymOrAnUnassignedClientIs404() {
    Member outsider = data.member(data.gym(), "client");
    UUID foreignClient = data.clientProfile(outsider);

    clone(coach, template, forClient(foreignClient)).then().statusCode(404);
    clone(otherCoach, template, forClient(clientId)).then().statusCode(404);
    clone(admin, template, forClient(clientId)).then().statusCode(201);
  }

  @Test
  void aProgramOfSomeoneElsesClientCannotBeCopiedByAnUnassignedTrainer() {
    String copy = clone(coach, template, forClient(clientId)).path("id");

    clone(otherCoach, copy, "{}").then().statusCode(404);
  }

  @Test
  void onlyGymAdminsAndTrainersCanCloneAndUnknownProgramsAreNotFound() {
    for (Member who : new Member[] {nutritionist, client}) {
      clone(who, template, "{}").then().statusCode(403);
    }
    clone(coach, UUID.randomUUID().toString(), "{}").then().statusCode(404);
    Member outsider = data.member(data.gym(), "gym_admin");
    clone(outsider, template, "{}").then().statusCode(404);
  }

  @Test
  void theCopyShowsUpInTheClientsListOnceActive() {
    String copy = clone(coach, template, forClient(clientId)).path("id");
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("client_id", clientId)
        .get(base())
        .then()
        .body("data.id", hasItem(copy))
        .body("data.id", not(hasItem(template)));
  }
}
