package com.gym.identity;

import static io.restassured.RestAssured.given;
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
class MeResourceTest {

  @Inject TestData data;

  UUID gym;
  Member client;

  @BeforeEach
  void seed() {
    gym = data.gym();
    client = data.member(gym, "client");
  }

  @Test
  void meShowsTheUserAndEveryGymTheyBelongTo() {
    UUID otherGym = data.gym();
    data.addMembership(client, otherGym, "trainer");

    given()
        .auth()
        .oauth2(client.token(gym, otherGym))
        .when()
        .get("/me")
        .then()
        .statusCode(200)
        .body("user.id", equalTo(client.userId().toString()))
        .body("user.full_name", equalTo("Person client"))
        .body("user.locale", equalTo("en"))
        .body("is_platform_admin", equalTo(false))
        .body("memberships", hasSize(2))
        .body("memberships.role", hasItem("client"))
        .body("memberships.role", hasItem("trainer"))
        .body("memberships[0].user.email", notNullValue());
  }

  @Test
  void aClientMembershipCarriesTheClientProfileId() {
    UUID clientId = data.clientProfile(client);

    given()
        .auth()
        .oauth2(client.token())
        .when()
        .get("/me")
        .then()
        .statusCode(200)
        .body("memberships[0].client_id", equalTo(clientId.toString()));
  }

  @Test
  void aStaffMembershipHasNoClientId() {
    Member staff = data.member(gym, "trainer");

    given()
        .auth()
        .oauth2(staff.token())
        .when()
        .get("/me")
        .then()
        .statusCode(200)
        .body("memberships[0].client_id", nullValue());
  }

  @Test
  void aPlatformAdminIsFlagged() {
    Member admin = data.platformAdmin();

    given()
        .auth()
        .oauth2(admin.token())
        .when()
        .get("/me")
        .then()
        .statusCode(200)
        .body("is_platform_admin", equalTo(true));
  }

  @Test
  void aDeletedGymIsLeftOut() {
    UUID closed = data.gym();
    data.addMembership(client, closed, "trainer");
    data.closeGym(closed);

    given()
        .auth()
        .oauth2(client.token(gym, closed))
        .when()
        .get("/me")
        .then()
        .statusCode(200)
        .body("memberships", hasSize(1));
  }

  @Test
  void noTokenIs401() {
    given().when().get("/me").then().statusCode(401);
    given()
        .contentType("application/json")
        .body("{\"phone\":\"1\"}")
        .patch("/me")
        .then()
        .statusCode(401);
  }

  @Test
  void aTokenForAnUnknownPersonIs403() {
    String stranger =
        com.gym.support.TestTokens.forUser(
            "sub-nobody", java.util.Set.of("client"), java.util.List.of());
    given().auth().oauth2(stranger).when().get("/me").then().statusCode(403);
  }

  @Test
  void switchingToImperialIsSavedAndShownBack() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"display_units\":\"imperial\",\"preferred_name\":\"Chris\"}")
        .when()
        .patch("/me")
        .then()
        .statusCode(200)
        .body("display_units", equalTo("imperial"))
        .body("preferred_name", equalTo("Chris"))
        .body("full_name", equalTo("Person client"));

    given()
        .auth()
        .oauth2(client.token())
        .when()
        .get("/me")
        .then()
        .body("user.display_units", equalTo("imperial"));
  }

  @Test
  void anExplicitNullClearsAnOptionalField() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"phone\":\"+14155550123\"}")
        .patch("/me")
        .then()
        .statusCode(200)
        .body("phone", equalTo("+14155550123"));

    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"phone\":null}")
        .patch("/me")
        .then()
        .statusCode(200)
        .body("phone", nullValue());
  }

  @Test
  void anUnknownUnitIs422() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"display_units\":\"stone\"}")
        .when()
        .patch("/me")
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("display_units"));
  }

  @Test
  void aBlankNameIs422() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"full_name\":\"  \"}")
        .when()
        .patch("/me")
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("full_name"));
  }

  @Test
  void anEmptyBodyOrAnUnknownPropertyIs400() {
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{}")
        .patch("/me")
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(client.token())
        .contentType("application/json")
        .body("{\"email\":\"new@example.com\"}")
        .patch("/me")
        .then()
        .statusCode(400);
  }
}
