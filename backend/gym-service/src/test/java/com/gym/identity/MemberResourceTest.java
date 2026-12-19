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
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class MemberResourceTest {

  @Inject TestData data;

  UUID gym;
  Member admin;
  Member trainer;

  @BeforeEach
  void seed() {
    gym = data.gym();
    admin = data.member(gym, "gym_admin");
    trainer = data.member(gym, "trainer");
  }

  private String base() {
    return "/gyms/" + gym + "/members";
  }

  private static String invite(String email, String role) {
    return "{\"email\":\"" + email + "\",\"full_name\":\"Tom Trainer\",\"role\":\"" + role + "\"}";
  }

  private static String email() {
    return "tom-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
  }

  private String inviteAsAdmin(String email, String role) {
    return given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(email, role))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  @Test
  void aGymAdminInvitesAStaffMemberWhoShowsAsInvited() {
    String email = email();

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(email, "trainer"))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .header("Location", containsString("/members/"))
        .body("role", equalTo("trainer"))
        .body("status", equalTo("invited"))
        .body("gym_id", equalTo(gym.toString()))
        .body("user.email", equalTo(email))
        .body("user.full_name", equalTo("Tom Trainer"))
        .body("ended_at", nullValue());
  }

  @Test
  void theInvitedPersonIsToldInTheirNotificationList() {
    Member other = data.member(data.gym(), "trainer");

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(data.emailOf(other), "nutritionist"))
        .when()
        .post(base())
        .then()
        .statusCode(201);

    given()
        .auth()
        .oauth2(other.token(other.gymId(), gym))
        .when()
        .get(base().replace("/members", "/notifications"))
        .then()
        .statusCode(200)
        .body("data[0].kind", equalTo("staff_invited"))
        .body("data[0].body", containsString("nutritionist"));
  }

  @Test
  void anInvitedPersonShowsInTheInvitedFilter() {
    String email = email();
    inviteAsAdmin(email, "nutritionist");

    given()
        .auth()
        .oauth2(admin.token())
        .when()
        .get(base() + "?status=invited")
        .then()
        .statusCode(200)
        .body("data.user.email", hasItem(email));
  }

  @Test
  void aSecondInviteForTheSamePersonIs409() {
    String email = email();
    inviteAsAdmin(email, "trainer");

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(email.toUpperCase(), "nutritionist"))
        .when()
        .post(base())
        .then()
        .statusCode(409)
        .contentType(containsString("application/problem+json"));
  }

  @Test
  void aPersonOfAnotherGymCanBeInvitedHereToo() {
    Member other = data.member(data.gym(), "trainer");
    String otherEmail = data.emailOf(other);

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(otherEmail, "trainer"))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .body("user_id", equalTo(other.userId().toString()));
  }

  @Test
  void onlyAGymAdminCanInvite() {
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body(invite(email(), "trainer"))
        .when()
        .post(base())
        .then()
        .statusCode(403);
  }

  @Test
  void anInvalidRoleOrEmailIs422() {
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(email(), "boss"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("role"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite(email(), "client"))
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("role"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(invite("not-an-email", "trainer"))
        .post(base())
        .then()
        .statusCode(422);
  }

  @Test
  void staffCanListAndFilterMembersButAClientCannot() {
    Member client = data.member(gym, "client");
    inviteAsAdmin(email(), "trainer");

    given()
        .auth()
        .oauth2(trainer.token())
        .queryParam("role", "trainer")
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data.role", org.hamcrest.Matchers.everyItem(equalTo("trainer")))
        .body("data", hasSize(2))
        .body("pagination.has_more", equalTo(false));
    given()
        .auth()
        .oauth2(trainer.token())
        .queryParam("status", "invited")
        .when()
        .get(base())
        .then()
        .body("data", hasSize(1));
    given().auth().oauth2(client.token()).when().get(base()).then().statusCode(403);
  }

  @Test
  void listPagesNewestFirst() {
    inviteAsAdmin(email(), "trainer");
    given()
        .auth()
        .oauth2(admin.token())
        .queryParam("limit", 1)
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data", hasSize(1))
        .body("pagination.has_more", equalTo(true))
        .body("pagination.next_cursor", notNullValue());
  }

  @Test
  void aMemberOfAnotherGymIs404() {
    UUID otherGym = data.gym();
    Member outsider = data.member(otherGym, "trainer");

    given()
        .auth()
        .oauth2(admin.token())
        .when()
        .get(base() + "/" + outsider.membershipId())
        .then()
        .statusCode(404);
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"status\":\"ended\"}")
        .when()
        .patch(base() + "/" + outsider.membershipId())
        .then()
        .statusCode(404);
    given().auth().oauth2(outsider.token()).when().get(base()).then().statusCode(404);
  }

  @Test
  void deactivatingStampsTheEndDateAndTheMemberLeavesTheirGymList() {
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"status\":\"ended\"}")
        .when()
        .patch(base() + "/" + trainer.membershipId())
        .then()
        .statusCode(200)
        .body("status", equalTo("ended"))
        .body("ended_at", notNullValue());

    given()
        .auth()
        .oauth2(trainer.token())
        .when()
        .get("/me")
        .then()
        .statusCode(200)
        .body("memberships", hasSize(0));
  }

  @Test
  void aRoleCanChangeBetweenStaffRolesButNotToOrFromClient() {
    Member client = data.member(gym, "client");

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"role\":\"nutritionist\"}")
        .patch(base() + "/" + trainer.membershipId())
        .then()
        .statusCode(200)
        .body("role", equalTo("nutritionist"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"role\":\"client\"}")
        .patch(base() + "/" + trainer.membershipId())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("role"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"role\":\"trainer\"}")
        .patch(base() + "/" + client.membershipId())
        .then()
        .statusCode(422);
  }

  @Test
  void anUnknownStatusIs422AndAnEmptyBodyIs400AndOnlyAdminsCanChange() {
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"status\":\"vanished\"}")
        .patch(base() + "/" + trainer.membershipId())
        .then()
        .statusCode(422);
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{}")
        .patch(base() + "/" + trainer.membershipId())
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(trainer.token())
        .contentType("application/json")
        .body("{\"status\":\"paused\"}")
        .patch(base() + "/" + trainer.membershipId())
        .then()
        .statusCode(403);
  }
}
