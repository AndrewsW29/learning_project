package com.gym.training;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ExerciseSearchResourceTest {

  @Inject TestData data;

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

  private String exercises() {
    return "/gyms/" + gym + "/exercises";
  }

  private void injure(String region, String status) {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"body_region\":\"" + region + "\",\"status\":\"" + status + "\"}")
        .post("/gyms/" + gym + "/clients/" + clientId + "/injuries")
        .then()
        .statusCode(201);
  }

  private String gymExercise(String name, String pattern, boolean active) {
    UUID id = UUID.randomUUID();
    data.sql(
        "insert into exercises (id, gym_id, name, category, movement_pattern, is_active) "
            + "values (?, ?, ?, 'strength', ?::movement_pattern, ?)",
        id,
        gym,
        name,
        pattern,
        active);
    return id.toString();
  }

  @Test
  void listsThePlatformLibraryAndTheGymsOwnExercisesAToZ() {
    String own = "Aaa " + UUID.randomUUID();
    gymExercise(own, "core", true);
    UUID otherGym = data.gym();
    data.sql(
        "insert into exercises (gym_id, name) values (?, ?)", otherGym, "Zzz other gym secret");

    List<String> names =
        given()
            .auth()
            .oauth2(coach.token())
            .queryParam("limit", 100)
            .get(exercises())
            .then()
            .statusCode(200)
            .body("data.name", hasItem("Barbell bench press"))
            .body("data.name", hasItem(own))
            .body("data.name", not(hasItem("Zzz other gym secret")))
            .extract()
            .path("data.name");
    List<String> sorted = new ArrayList<>(names);
    sorted.sort(String.CASE_INSENSITIVE_ORDER);
    assertThat(names).isEqualTo(sorted);
    assertThat(names.get(0)).isEqualTo(own);
  }

  @Test
  void aRetiredExerciseIsHiddenFromTheList() {
    String name = "Retired " + UUID.randomUUID();
    gymExercise(name, "core", false);

    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("q", name)
        .get(exercises())
        .then()
        .statusCode(200)
        .body("data", hasSize(0));
  }

  @Test
  void searchesByNameAndFiltersByPatternMuscleEquipmentCategoryAndDifficulty() {
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("q", "BENCH")
        .get(exercises())
        .then()
        .body("data.name", hasItem("Barbell bench press"))
        .body("data.name", not(hasItem("Pull-up")));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("movement_pattern", "pull")
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .body("data.movement_pattern", everyItem(equalTo("pull")))
        .body("data.name", hasItem("Pull-up"));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("muscle", "chest")
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .body("data.name", hasItem("Barbell bench press"))
        .body("data.name", not(hasItem("Pull-up")));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("equipment", "cable")
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .body("data.name", hasItem("Cable lateral raise"))
        .body("data.name", not(hasItem("Barbell bench press")));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("category", "cardio")
        .get(exercises())
        .then()
        .body("data.name", hasItem("Treadmill run"));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("difficulty", "intermediate")
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .body("data.difficulty", everyItem(equalTo("intermediate")));
  }

  @Test
  void eachExerciseShowsItsMusclesEquipmentAndContraindications() {
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("q", "Barbell bench press")
        .get(exercises())
        .then()
        .body("data[0].muscles.role", hasItem("primary"))
        .body("data[0].muscles.muscle_id", everyItem(notNullValue()))
        .body("data[0].equipment_ids", hasSize(2))
        .body("data[0].contraindications.body_region", hasItem("shoulder"))
        .body("data[0].is_active", equalTo(true));
  }

  @Test
  void aShoulderInjuryHidesTheExercisesThatLoadItWhenAskedTo() {
    injure("shoulder", "active");

    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("safe_for_client_id", clientId)
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .statusCode(200)
        .body("data.name", not(hasItem("Barbell bench press")))
        .body("data.name", not(hasItem("Seated dumbbell shoulder press")))
        .body("data.name", hasItem("Barbell row"));
    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .body("data.name", hasItem("Barbell bench press"));
  }

  @Test
  void aResolvedInjuryNoLongerHidesAnything() {
    injure("shoulder", "resolved");

    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("safe_for_client_id", clientId)
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .body("data.name", hasItem("Barbell bench press"));
  }

  @Test
  void aClientCanFilterForThemselvesButNotForSomeoneElse() {
    injure("knee", "recovering");

    given()
        .auth()
        .oauth2(client.token())
        .queryParam("safe_for_client_id", clientId)
        .queryParam("limit", 100)
        .get(exercises())
        .then()
        .statusCode(200)
        .body("data.name", not(hasItem("Barbell back squat")));
    given()
        .auth()
        .oauth2(client.token())
        .queryParam("safe_for_client_id", UUID.randomUUID())
        .get(exercises())
        .then()
        .statusCode(404);
  }

  @Test
  void anUnassignedTrainerCannotFilterForTheClient() {
    given()
        .auth()
        .oauth2(otherCoach.token())
        .queryParam("safe_for_client_id", clientId)
        .get(exercises())
        .then()
        .statusCode(404);
  }

  @Test
  void pagesAToZWithoutOverlap() {
    var first =
        given()
            .auth()
            .oauth2(coach.token())
            .queryParam("limit", 3)
            .get(exercises())
            .then()
            .statusCode(200)
            .body("data", hasSize(3))
            .body("pagination.has_more", equalTo(true))
            .extract();
    String cursor = first.path("pagination.next_cursor");
    List<String> firstIds = first.path("data.id");

    given()
        .auth()
        .oauth2(coach.token())
        .queryParam("limit", 3)
        .queryParam("cursor", cursor)
        .get(exercises())
        .then()
        .body("data", hasSize(3))
        .body("data.id", everyItem(not(org.hamcrest.Matchers.in(firstIds))));
  }

  @Test
  void badFiltersAreRejected() {
    for (String[] bad :
        new String[][] {
          {"category", "dance"},
          {"movement_pattern", "fly"},
          {"difficulty", "elite"},
          {"cursor", "not-a-cursor"}
        }) {
      given()
          .auth()
          .oauth2(coach.token())
          .queryParam(bad[0], bad[1])
          .get(exercises())
          .then()
          .statusCode(400);
    }
  }

  @Test
  void anotherGymAndNoTokenAreRefused() {
    Member outsider = data.member(data.gym(), "trainer");

    given().auth().oauth2(outsider.token()).get(exercises()).then().statusCode(404);
    given().get(exercises()).then().statusCode(401);
  }

  @Test
  void musclesAndEquipmentAreReferenceDataForEveryone() {
    given()
        .auth()
        .oauth2(client.token())
        .get("/muscles")
        .then()
        .statusCode(200)
        .body("data.code", hasItem("chest"))
        .body("data[0].muscle_group", notNullValue())
        .body("data.size()", greaterThan(10));
    given()
        .auth()
        .oauth2(client.token())
        .get("/equipment")
        .then()
        .statusCode(200)
        .body("data.code", hasItem("barbell"));
    given().get("/muscles").then().statusCode(401);
    given().get("/equipment").then().statusCode(401);
  }
}
