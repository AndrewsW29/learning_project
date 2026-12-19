package com.gym.identity;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import com.gym.support.TestTokens;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class GymResourceTest {

  @Inject TestData data;

  String platformAdmin;
  UUID gym;
  Member gymAdmin;

  @BeforeEach
  void seed() {
    platformAdmin = TestTokens.forUser("sub-platform", Set.of("platform_admin"), List.of());
    gym = data.gym();
    gymAdmin = data.member(gym, "gym_admin");
  }

  private static String slug() {
    return "gym-" + UUID.randomUUID().toString().substring(0, 8);
  }

  private static String body(String slug) {
    return "{\"name\":\"Iron Works\",\"slug\":\""
        + slug
        + "\",\"timezone\":\"America/Los_Angeles\",\"country_code\":\"US\","
        + "\"first_admin_email\":\"ana-"
        + slug
        + "@example.com\"}";
  }

  private String create(String slug) {
    return given()
        .auth()
        .oauth2(platformAdmin)
        .contentType("application/json")
        .body(body(slug))
        .when()
        .post("/gyms")
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  @Test
  void aPlatformAdminCreatesAGymWithDefaults() {
    String slug = slug();
    given()
        .auth()
        .oauth2(platformAdmin)
        .contentType("application/json")
        .body(body(slug))
        .when()
        .post("/gyms")
        .then()
        .statusCode(201)
        .header("Location", containsString("/gyms/"))
        .body("slug", equalTo(slug))
        .body("default_units", equalTo("metric"))
        .body("deleted_at", nullValue())
        .body("created_at", notNullValue());
  }

  @Test
  void aTakenSlugIs409() {
    String slug = slug();
    create(slug);
    given()
        .auth()
        .oauth2(platformAdmin)
        .contentType("application/json")
        .body(body(slug))
        .when()
        .post("/gyms")
        .then()
        .statusCode(409)
        .contentType(containsString("application/problem+json"));
  }

  @Test
  void aBadSlugOrMissingAdminEmailIs422() {
    given()
        .auth()
        .oauth2(platformAdmin)
        .contentType("application/json")
        .body("{\"name\":\"X\",\"slug\":\"Not A Slug\",\"first_admin_email\":\"a@b.co\"}")
        .when()
        .post("/gyms")
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("slug"));
    given()
        .auth()
        .oauth2(platformAdmin)
        .contentType("application/json")
        .body("{\"name\":\"X\",\"slug\":\"ok-slug\"}")
        .when()
        .post("/gyms")
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("firstAdminEmail"));
  }

  @Test
  void anUnknownTimezoneIs422() {
    given()
        .auth()
        .oauth2(platformAdmin)
        .contentType("application/json")
        .body(body(slug()).replace("America/Los_Angeles", "Mars/Base"))
        .when()
        .post("/gyms")
        .then()
        .statusCode(422);
  }

  @Test
  void aGymAdminCannotCreateListOrDeleteGyms() {
    given()
        .auth()
        .oauth2(gymAdmin.token())
        .contentType("application/json")
        .body(body(slug()))
        .when()
        .post("/gyms")
        .then()
        .statusCode(403);
    given().auth().oauth2(gymAdmin.token()).when().get("/gyms").then().statusCode(403);
    given().auth().oauth2(gymAdmin.token()).when().delete("/gyms/" + gym).then().statusCode(403);
  }

  @Test
  void aPlatformAdminListsGymsAndSearchesBySlug() {
    String slug = slug();
    create(slug);
    given()
        .auth()
        .oauth2(platformAdmin)
        .queryParam("q", slug)
        .when()
        .get("/gyms")
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("data[0].slug", equalTo(slug))
        .body("pagination.has_more", equalTo(false));
  }

  @Test
  void listPagesNewestFirst() {
    create(slug());
    create(slug());
    given()
        .auth()
        .oauth2(platformAdmin)
        .queryParam("limit", 1)
        .when()
        .get("/gyms")
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("pagination.has_more", equalTo(true))
        .body("pagination.next_cursor", notNullValue());
  }

  @Test
  void aGymAdminReadsAndUpdatesTheirOwnGymButNotTheSlug() {
    given()
        .auth()
        .oauth2(gymAdmin.token())
        .when()
        .get("/gyms/" + gym)
        .then()
        .statusCode(200)
        .body("id", equalTo(gym.toString()));
    given()
        .auth()
        .oauth2(gymAdmin.token())
        .contentType("application/json")
        .body("{\"name\":\"Renamed\",\"default_units\":\"imperial\"}")
        .when()
        .patch("/gyms/" + gym)
        .then()
        .statusCode(200)
        .body("name", equalTo("Renamed"))
        .body("default_units", equalTo("imperial"));
    given()
        .auth()
        .oauth2(gymAdmin.token())
        .contentType("application/json")
        .body("{\"slug\":\"nope\"}")
        .when()
        .patch("/gyms/" + gym)
        .then()
        .statusCode(400);
  }

  @Test
  void aTrainerCannotUpdateTheGym() {
    Member trainer = data.member(gym, "trainer");
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{\"name\":\"Nope\"}")
        .when()
        .patch("/gyms/" + gym)
        .then()
        .statusCode(403);
  }

  @Test
  void anotherGymIs404NeverForbidden() {
    UUID other = data.gym();
    given().auth().oauth2(gymAdmin.token()).when().get("/gyms/" + other).then().statusCode(404);
    given()
        .auth()
        .oauth2(gymAdmin.token())
        .contentType("application/json")
        .body("{\"name\":\"Hijack\"}")
        .when()
        .patch("/gyms/" + other)
        .then()
        .statusCode(404);
  }

  @Test
  void deleteSoftDeletesAndHidesTheGym() {
    String id = create(slug());
    given().auth().oauth2(platformAdmin).when().delete("/gyms/" + id).then().statusCode(204);
    given().auth().oauth2(platformAdmin).when().get("/gyms/" + id).then().statusCode(404);
    given().auth().oauth2(platformAdmin).when().delete("/gyms/" + id).then().statusCode(404);
    given()
        .auth()
        .oauth2(platformAdmin)
        .queryParam("q", id)
        .when()
        .get("/gyms")
        .then()
        .body("data", hasSize(0));
  }
}
