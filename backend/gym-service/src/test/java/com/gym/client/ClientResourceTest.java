package com.gym.client;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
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
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ClientResourceTest {

  @Inject TestData data;
  @Inject AgroalDataSource dataSource;

  UUID gym;
  Member admin;
  Member trainer;
  Member otherTrainer;
  Member nutritionist;

  @BeforeEach
  void seed() {
    gym = data.gym();
    admin = data.member(gym, "gym_admin");
    trainer = data.member(gym, "trainer");
    otherTrainer = data.member(gym, "trainer");
    nutritionist = data.member(gym, "nutritionist");
  }

  private String base() {
    return "/gyms/" + gym + "/clients";
  }

  private static String email() {
    return "chris-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
  }

  private static String body(String email, double height) {
    return "{\"email\":\""
        + email
        + "\",\"full_name\":\"Chris Client\",\"date_of_birth\":\"1994-03-18\","
        + "\"sex_for_formulas\":\"male\",\"height_cm\":"
        + height
        + ",\"activity_level\":\"moderate\"}";
  }

  private String create(Member by, String email) {
    return given()
        .auth()
        .oauth2(by.token())
        .contentType("application/json")
        .body(body(email, 178))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .extract()
        .path("id");
  }

  @Test
  void staffCreateAClientWithDefaults() {
    String email = email();

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(body(email, 178))
        .when()
        .post(base())
        .then()
        .statusCode(201)
        .header("Location", containsString("/clients/"))
        .body("user.email", equalTo(email))
        .body("height_cm", equalTo(178.0f))
        .body("sex_for_formulas", equalTo("male"))
        .body("training_experience", equalTo("beginner"))
        .body("equipment_access", equalTo("full_gym"))
        .body("activity_level", equalTo("moderate"))
        .body("membership_status", equalTo("active"))
        .body("assigned_staff", hasSize(0))
        .body("deleted_at", nullValue());
  }

  @Test
  void aTrainerWhoCreatesAClientIsAssignedAndSeesThem() {
    String id = create(trainer, email());

    given()
        .auth()
        .oauth2(trainer.token())
        .when()
        .get(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("assigned_staff", hasSize(1))
        .body("assigned_staff[0].assignment_role", equalTo("trainer"));
    given()
        .auth()
        .oauth2(otherTrainer.token())
        .when()
        .get(base() + "/" + id)
        .then()
        .statusCode(404);
  }

  @Test
  void aHeightOutside100To250Is422NamingTheField() {
    for (double height : new double[] {90, 300}) {
      given()
          .auth()
          .oauth2(admin.token())
          .contentType("application/json")
          .body(body(email(), height))
          .when()
          .post(base())
          .then()
          .statusCode(422)
          .body("errors.field", hasItem("height_cm"));
    }
  }

  @Test
  void missingRequiredFieldsAreReportedTogether() {
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"full_name\":\"X\"}")
        .when()
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("email"))
        .body("errors.field", hasItem("heightCm"));
  }

  @Test
  void anUnknownEnumOrAFutureBirthDateIs422() {
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(body(email(), 178).replace("\"male\"", "\"robot\""))
        .when()
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("sex_for_formulas"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(body(email(), 178).replace("1994-03-18", "2999-01-01"))
        .when()
        .post(base())
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("date_of_birth"));
  }

  @Test
  void theSameEmailTwiceIs409() {
    String email = email();
    create(admin, email);

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(body(email.toUpperCase(), 178))
        .when()
        .post(base())
        .then()
        .statusCode(409);
  }

  @Test
  void aNutritionistOrAClientCannotCreateClients() {
    Member client = data.member(gym, "client");
    for (Member who : new Member[] {nutritionist, client}) {
      given()
          .auth()
          .oauth2(who.token())
          .contentType("application/json")
          .body(body(email(), 178))
          .when()
          .post(base())
          .then()
          .statusCode(403);
    }
  }

  @Test
  void aClientReadsOnlyTheirOwnProfile() {
    String email = email();
    String id = create(admin, email);
    Member self = data.memberByEmail(gym, email);
    String otherId = create(admin, email());

    given().auth().oauth2(self.token()).when().get(base() + "/" + id).then().statusCode(200);
    given().auth().oauth2(self.token()).when().get(base() + "/" + otherId).then().statusCode(404);
  }

  @Test
  void aStaffReadIsAuditedButTheClientReadingThemselvesIsNot() throws Exception {
    String email = email();
    String id = create(admin, email);
    Member self = data.memberByEmail(gym, email);

    given().auth().oauth2(self.token()).when().get(base() + "/" + id).then().statusCode(200);
    assertThat(auditRows("client.read", id)).isZero();

    given().auth().oauth2(admin.token()).when().get(base() + "/" + id).then().statusCode(200);
    assertThat(auditRows("client.read", id)).isEqualTo(1);
  }

  @Test
  void listShowsATrainerOnlyTheirClientsAndAnAdminEveryone() {
    String mine = create(trainer, email());
    String theirs = create(otherTrainer, email());

    given()
        .auth()
        .oauth2(trainer.token())
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data.id", hasItem(mine))
        .body("data", hasSize(1));
    given()
        .auth()
        .oauth2(admin.token())
        .when()
        .get(base())
        .then()
        .body("data.id", hasItem(mine))
        .body("data.id", hasItem(theirs));
  }

  @Test
  void listSearchesByNameAndPages() {
    String email = email();
    create(admin, email);
    create(admin, email());

    given()
        .auth()
        .oauth2(admin.token())
        .queryParam("q", email.substring(0, 12))
        .when()
        .get(base())
        .then()
        .body("data", hasSize(1))
        .body("data.user.email", everyItem(equalTo(email)));
    given()
        .auth()
        .oauth2(admin.token())
        .queryParam("limit", 1)
        .when()
        .get(base())
        .then()
        .body("data", hasSize(1))
        .body("pagination.has_more", equalTo(true))
        .body("pagination.next_cursor", notNullValue());
  }

  @Test
  void aClientAndANutritionistFollowTheListRules() {
    Member client = data.member(gym, "client");
    data.clientProfile(client);
    given().auth().oauth2(client.token()).when().get(base()).then().statusCode(403);
    given()
        .auth()
        .oauth2(nutritionist.token())
        .when()
        .get(base())
        .then()
        .statusCode(200)
        .body("data", hasSize(0));
  }

  @Test
  void staffCanChangeAnyFieldAndAClientOnlyTheirOwnContactAndPreferences() {
    String email = email();
    String id = create(admin, email);
    Member self = data.memberByEmail(gym, email);

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body(
            "{\"height_cm\":181.5,\"training_experience\":\"advanced\",\"notes\":\"left shoulder\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("height_cm", equalTo(181.5f))
        .body("training_experience", equalTo("advanced"))
        .body("notes", equalTo("left shoulder"));
    given()
        .auth()
        .oauth2(self.token())
        .contentType("application/json")
        .body(
            "{\"days_per_week\":4,\"equipment_access\":\"home_basic\",\"emergency_contact_name\":\"Dana\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("days_per_week", equalTo(4))
        .body("equipment_access", equalTo("home_basic"))
        .body("emergency_contact_name", equalTo("Dana"));
    given()
        .auth()
        .oauth2(self.token())
        .contentType("application/json")
        .body("{\"height_cm\":150}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(403);
  }

  @Test
  void anExplicitNullClearsAnOptionalField() {
    String id = create(admin, email());
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"notes\":\"hello\"}")
        .patch(base() + "/" + id)
        .then()
        .body("notes", equalTo("hello"));

    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"notes\":null}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(200)
        .body("notes", nullValue());
  }

  @Test
  void badUpdatesAreRejected() {
    String id = create(admin, email());
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"height_cm\":90}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(422)
        .body("errors.field", hasItem("height_cm"));
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"days_per_week\":9}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(422);
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(admin.token())
        .contentType("application/json")
        .body("{\"email\":\"x@y.co\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(400);
    given()
        .auth()
        .oauth2(nutritionist.token())
        .contentType("application/json")
        .body("{\"notes\":\"x\"}")
        .patch(base() + "/" + id)
        .then()
        .statusCode(403);
  }

  @Test
  void deleteIsAdminOnlySoftAndAudited() throws Exception {
    String id = create(admin, email());

    given().auth().oauth2(trainer.token()).when().delete(base() + "/" + id).then().statusCode(403);
    given().auth().oauth2(admin.token()).when().delete(base() + "/" + id).then().statusCode(204);

    given().auth().oauth2(admin.token()).when().get(base() + "/" + id).then().statusCode(404);
    given().auth().oauth2(admin.token()).when().delete(base() + "/" + id).then().statusCode(404);
    assertThat(auditRows("client.deleted", id)).isEqualTo(1);
    given()
        .auth()
        .oauth2(admin.token())
        .when()
        .get(base())
        .then()
        .body("data.id", org.hamcrest.Matchers.not(hasItem(id)));
  }

  @Test
  void anotherGymIs404() {
    String id = create(admin, email());
    UUID otherGym = data.gym();
    Member outsider = data.member(otherGym, "gym_admin");

    given()
        .auth()
        .oauth2(outsider.token())
        .when()
        .get("/gyms/" + gym + "/clients/" + id)
        .then()
        .statusCode(404);
    given()
        .auth()
        .oauth2(outsider.token())
        .when()
        .get("/gyms/" + otherGym + "/clients/" + id)
        .then()
        .statusCode(404);
  }

  private int auditRows(String action, String clientId) throws Exception {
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
