package com.gym.client.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.client.domain.Client.NewClient;
import com.gym.client.domain.Client.Person;
import com.gym.client.domain.Client.SelfChange;
import com.gym.client.domain.Client.StaffChange;
import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ClientTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 19);
  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private static NewClient input(Double height, String sex, LocalDate birth) {
    return new NewClient(
        new Person("  Chris@Example.com ", " Chris Client ", " ", null),
        birth,
        sex,
        null,
        height,
        null,
        null,
        null,
        null,
        null,
        null,
        "  ");
  }

  private static Client client() {
    NewClient n = input(178.0, "male", LocalDate.of(1994, 3, 18)).checked(TODAY);
    return new Client(
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        UUID.randomUUID(),
        n.dateOfBirth(),
        n.sexForFormulas(),
        n.genderIdentity(),
        n.heightCm(),
        n.trainingExperience(),
        n.daysPerWeek(),
        n.equipmentAccess(),
        n.activityLevel(),
        null,
        null,
        null,
        NOW,
        NOW,
        n.person(),
        "active",
        List.of());
  }

  private static StaffChange staff(
      Change<Double> height, Change<String> notes, Change<Integer> days) {
    return new StaffChange(
        Change.keep(),
        Change.keep(),
        Change.keep(),
        height,
        Change.keep(),
        days,
        Change.keep(),
        Change.keep(),
        Change.keep(),
        Change.keep(),
        notes);
  }

  private static void assertInvalid(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.field()).isEqualTo(field));
  }

  @Test
  void aNewClientIsNormalisedAndTakesDefaults() {
    NewClient n = input(178.0, "male", LocalDate.of(1994, 3, 18)).checked(TODAY);

    assertThat(n.person().email()).isEqualTo("chris@example.com");
    assertThat(n.person().fullName()).isEqualTo("Chris Client");
    assertThat(n.person().preferredName()).isNull();
    assertThat(n.trainingExperience()).isEqualTo("beginner");
    assertThat(n.equipmentAccess()).isEqualTo("full_gym");
    assertThat(n.activityLevel()).isEqualTo("light");
    assertThat(n.notes()).isNull();
  }

  @Test
  void heightMustBeBetween100And250() {
    assertThat(input(100.0, "male", LocalDate.of(1990, 1, 1)).checked(TODAY).heightCm())
        .isEqualTo(100.0);
    assertThat(input(250.0, "male", LocalDate.of(1990, 1, 1)).checked(TODAY).heightCm())
        .isEqualTo(250.0);
    assertInvalid(() -> input(99.9, "male", LocalDate.of(1990, 1, 1)).checked(TODAY), "height_cm");
    assertInvalid(() -> input(250.1, "male", LocalDate.of(1990, 1, 1)).checked(TODAY), "height_cm");
    assertInvalid(() -> input(null, "male", LocalDate.of(1990, 1, 1)).checked(TODAY), "height_cm");
  }

  @Test
  void sexAndBirthDateAreChecked() {
    assertInvalid(
        () -> input(178.0, null, LocalDate.of(1990, 1, 1)).checked(TODAY), "sex_for_formulas");
    assertInvalid(
        () -> input(178.0, "robot", LocalDate.of(1990, 1, 1)).checked(TODAY), "sex_for_formulas");
    assertInvalid(() -> input(178.0, "male", null).checked(TODAY), "date_of_birth");
    assertInvalid(() -> input(178.0, "male", TODAY.plusDays(1)).checked(TODAY), "date_of_birth");
    assertInvalid(
        () -> input(178.0, "male", LocalDate.of(1850, 1, 1)).checked(TODAY), "date_of_birth");
  }

  @Test
  void emailAndNameAreRequired() {
    NewClient noEmail =
        new NewClient(
            new Person(" ", "Chris", null, null),
            LocalDate.of(1990, 1, 1),
            "male",
            null,
            178.0,
            null,
            null,
            null,
            null,
            null,
            null,
            null);
    assertInvalid(() -> noEmail.checked(TODAY), "email");
  }

  @Test
  void changeKeepsWhatIsNotSentAndClearsWhatIsSetToNull() {
    Client withNotes =
        client()
            .change(staff(Change.keep(), Change.set("left shoulder"), Change.set(4)), TODAY, NOW);

    assertThat(withNotes.notes()).isEqualTo("left shoulder");
    assertThat(withNotes.daysPerWeek()).isEqualTo(4);
    assertThat(withNotes.heightCm()).isEqualTo(178.0);

    Client cleared =
        withNotes.change(staff(Change.keep(), Change.set(null), Change.set(null)), TODAY, NOW);
    assertThat(cleared.notes()).isNull();
    assertThat(cleared.daysPerWeek()).isNull();
  }

  @Test
  void changeValidatesLikeCreate() {
    assertInvalid(
        () -> client().change(staff(Change.set(90.0), Change.keep(), Change.keep()), TODAY, NOW),
        "height_cm");
    assertInvalid(
        () -> client().change(staff(Change.keep(), Change.keep(), Change.set(8)), TODAY, NOW),
        "days_per_week");
    assertInvalid(
        () -> client().change(staff(Change.keep(), Change.keep(), Change.set(0)), TODAY, NOW),
        "days_per_week");
  }

  @Test
  void aSelfChangeTouchesOnlyItsFourFields() {
    SelfChange self =
        new SelfChange(
            Change.set(3), Change.set("bodyweight"), Change.set("Dana"), Change.set("+1555"));

    Client updated = client().change(self.asStaffChange(), TODAY, NOW);

    assertThat(updated.daysPerWeek()).isEqualTo(3);
    assertThat(updated.equipmentAccess()).isEqualTo("bodyweight");
    assertThat(updated.emergencyContactName()).isEqualTo("Dana");
    assertThat(updated.emergencyContactPhone()).isEqualTo("+1555");
    assertThat(updated.heightCm()).isEqualTo(178.0);
    assertThat(updated.updatedAt()).isEqualTo(NOW);
  }
}
