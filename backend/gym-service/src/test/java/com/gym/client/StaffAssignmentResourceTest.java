package com.gym.client;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;

import com.gym.support.TestData;
import com.gym.support.TestData.Member;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class StaffAssignmentResourceTest {

  @Inject TestData data;

  UUID gym;
  Member admin;
  Member trainer;
  Member nutritionist;
  Member clientMember;
  UUID clientId;

  @BeforeEach
  void seed() {
    gym = data.gym();
    admin = data.member(gym, "gym_admin");
    trainer = data.member(gym, "trainer");
    nutritionist = data.member(gym, "nutritionist");
    clientMember = data.member(gym, "client");
    clientId = data.clientProfile(clientMember);
  }

  private String base() {
    return "/gyms/" + gym + "/clients/" + clientId + "/staff";
  }

  private static String assign(Member staff, String role) {
    return "{\"staff_membership_id\":\""
        + staff.membershipId()
        + "\",\"assignment_role\":\""
        + role
        + "\"}";
  }

  private String assignAsAdmin(Member staff, String role) {
    return given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(staff, role))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  @Test
  void anAdminAssignsATrainerWhoThenSeesTheClient() {
    given()
        .auth()
        .oauth2(trainer.token())
        .when()
        .get("/gyms/" + gym + "/clients/" + clientId)
        .then()
        .statusCode(404);

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(trainer, "trainer"))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .header("Location", containsString("/staff/"))
        .body("assignment_role", equalTo("trainer"))
        .body("client_id", equalTo(clientId.toString()))
        .body("ends_on", nullValue())
        .body("starts_on", notNullValue());

    given()
        .auth()
        .oauth2(trainer.token())
        .when()
        .get("/gyms/" + gym + "/clients/" + clientId)
        .then()
        .statusCode(200)
        .body("assigned_staff.assignment_role", hasItem("trainer"));
  }

  @Test
  void aClientMembershipOrAWrongRoleIs422() {
    Member otherClient = data.member(gym, "client");
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(otherClient, "trainer"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("staff_membership_id"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(trainer, "nutritionist"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("staff_membership_id"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(admin, "gym_admin"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("assignment_role"));
  }

  @Test
  void aMembershipOfAnotherGymIs422() {
    Member outsider = data.member(data.gym(), "trainer");
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(outsider, "trainer"))
        .post(base())
        .then()
        .statusCode(422);
  }

  @Test
  void assigningTheSamePersonTwiceIs422() {
    assignAsAdmin(trainer, "trainer");
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(assign(trainer, "trainer"))
        .post(base())
        .then()
        .statusCode(422);
  }

  @Test
  void onlyAGymAdminCanAssignOrEnd() {
    String id = assignAsAdmin(trainer, "trainer");
    for (Member who : new Member[] {trainer, nutritionist, clientMember}) {
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body(assign(nutritionist, "nutritionist"))
          .post(base())
          .then()
          .statusCode(403);
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body("{\"ends_on\":\"2026-06-01\"}")
          .patch(base() + "/" + id)
          .then()
          .statusCode(403);
    }
  }

  @Test
  void endingAnAssignmentKeepsHistoryAndRemovesTheTrainersAccess() {
    String id =
        given()
            .auth()
            .oauth2(admin.token())
            .contentType("application/json")
            .body(
                "{\"staff_membership_id\":\""
                    + trainer.membershipId()
                    + "\",\"assignment_role\":\"trainer\",\"starts_on\":\"2026-01-01\"}")
            .post(base())
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"ends_on\":\"2026-06-01\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("ends_on", equalTo("2026-06-01"));

    given()
        .auth()
        .oauth2(trainer.token())
        .when()
        .get("/gyms/" + gym + "/clients/" + clientId)
        .then()
        .statusCode(404);
    given()
        .auth()
        .oauth2(admin.token())
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("data[0].ends_on", equalTo("2026-06-01"));
  }

  @Test
  void anEndDateBeforeTheStartIs422() {
    String id = assignAsAdmin(trainer, "trainer");
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"ends_on\":\"2000-01-01\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("ends_on"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(400);
  }

  @Test
  void listIsOpenToTheClientAndTheirStaffButNotToOutsiders() {
    assignAsAdmin(trainer, "trainer");
    Member stranger = data.member(gym, "trainer");

    given()
        .auth()
        .oauth2(clientMember.token())
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data", hasSize(1));
    given().auth().oauth2(trainer.token()).when().get(base()).then().statusCode(200);
    given().auth().oauth2(stranger.token()).when().get(base()).then().statusCode(404);
    given()
        .auth()
        .oauth2(data.member(data.gym(), "gym_admin").token())
        .when()
        .get(base())
        .then()
        .statusCode(404);
  }

  @Test
  void anAssignmentOfAnotherClientIs404() {
    UUID other = data.clientProfile(data.member(gym, "client"));
    String id =
        given()
            .auth()
            .oauth2(admin.token())
            .contentType("application/json")
            .body(assign(trainer, "trainer"))
            .post("/gyms/" + gym + "/clients/" + other + "/staff")
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"ends_on\":\"2030-01-01\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(404);
  }
}
