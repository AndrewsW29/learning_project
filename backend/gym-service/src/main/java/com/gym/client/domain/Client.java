package com.gym.client.domain;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A client's profile at one gym, with who they are and who looks after them. */
public record Client(
    UUID id,
    UUID gymId,
    UUID membershipId,
    UUID userId,
    LocalDate dateOfBirth,
    String sexForFormulas,
    String genderIdentity,
    double heightCm,
    String trainingExperience,
    Integer daysPerWeek,
    String equipmentAccess,
    String activityLevel,
    String emergencyContactName,
    String emergencyContactPhone,
    String notes,
    Instant createdAt,
    Instant updatedAt,
    Person person,
    String membershipStatus,
    List<AssignedStaff> assignedStaff) {

  public static final double MIN_HEIGHT_CM = 100;
  public static final double MAX_HEIGHT_CM = 250;
  private static final int MIN_DAYS = 1;
  private static final int MAX_DAYS = 7;
  private static final int OLDEST_BIRTH_YEAR = 1900;

  private static final Set<String> SEX = Set.of("male", "female");
  private static final Set<String> EXPERIENCE = Set.of("beginner", "intermediate", "advanced");
  private static final Set<String> EQUIPMENT = Set.of("full_gym", "home_basic", "bodyweight");
  private static final Set<String> ACTIVITY =
      Set.of("sedentary", "light", "moderate", "very_active", "extra_active");

  /** Who the client is as a person. */
  public record Person(String email, String fullName, String preferredName, String phone) {}

  /** A trainer or nutritionist currently looking after the client. */
  public record AssignedStaff(UUID staffMembershipId, String assignmentRole, String fullName) {}

  /** What staff supply when creating a client; omitted choices take their defaults. */
  public record NewClient(
      Person person,
      LocalDate dateOfBirth,
      String sexForFormulas,
      String genderIdentity,
      Double heightCm,
      String trainingExperience,
      Integer daysPerWeek,
      String equipmentAccess,
      String activityLevel,
      String emergencyContactName,
      String emergencyContactPhone,
      String notes) {

    /** Checks every field and fills the defaults; the result is what gets stored. */
    public NewClient checked(LocalDate today) {
      return new NewClient(
          new Person(
              Client.requiredText("email", person.email()).toLowerCase(java.util.Locale.ROOT),
              Client.requiredText("full_name", person.fullName()),
              Client.blankToNull(person.preferredName()),
              Client.blankToNull(person.phone())),
          Client.birthDate(dateOfBirth, today),
          Client.oneOf("sex_for_formulas", sexForFormulas, SEX, null),
          Client.blankToNull(genderIdentity),
          Client.height(heightCm),
          Client.oneOf("training_experience", trainingExperience, EXPERIENCE, "beginner"),
          Client.days(daysPerWeek),
          Client.oneOf("equipment_access", equipmentAccess, EQUIPMENT, "full_gym"),
          Client.oneOf("activity_level", activityLevel, ACTIVITY, "light"),
          Client.blankToNull(emergencyContactName),
          Client.blankToNull(emergencyContactPhone),
          Client.blankToNull(notes));
    }
  }

  /** A partial update by staff. */
  public record StaffChange(
      Change<LocalDate> dateOfBirth,
      Change<String> sexForFormulas,
      Change<String> genderIdentity,
      Change<Double> heightCm,
      Change<String> trainingExperience,
      Change<Integer> daysPerWeek,
      Change<String> equipmentAccess,
      Change<String> activityLevel,
      Change<String> emergencyContactName,
      Change<String> emergencyContactPhone,
      Change<String> notes) {}

  /** What a client may change about themselves. */
  public record SelfChange(
      Change<Integer> daysPerWeek,
      Change<String> equipmentAccess,
      Change<String> emergencyContactName,
      Change<String> emergencyContactPhone) {

    public StaffChange asStaffChange() {
      return new StaffChange(
          Change.keep(),
          Change.keep(),
          Change.keep(),
          Change.keep(),
          Change.keep(),
          daysPerWeek,
          equipmentAccess,
          Change.keep(),
          emergencyContactName,
          emergencyContactPhone,
          Change.keep());
    }
  }

  public Client change(StaffChange c, LocalDate today, Instant now) {
    return new Client(
        id,
        gymId,
        membershipId,
        userId,
        birthDate(c.dateOfBirth().or(dateOfBirth), today),
        oneOf("sex_for_formulas", c.sexForFormulas().or(sexForFormulas), SEX, null),
        blankToNull(c.genderIdentity().or(genderIdentity)),
        height(c.heightCm().or(heightCm)),
        oneOf(
            "training_experience", c.trainingExperience().or(trainingExperience), EXPERIENCE, null),
        days(c.daysPerWeek().or(daysPerWeek)),
        oneOf("equipment_access", c.equipmentAccess().or(equipmentAccess), EQUIPMENT, null),
        oneOf("activity_level", c.activityLevel().or(activityLevel), ACTIVITY, null),
        blankToNull(c.emergencyContactName().or(emergencyContactName)),
        blankToNull(c.emergencyContactPhone().or(emergencyContactPhone)),
        blankToNull(c.notes().or(notes)),
        createdAt,
        now,
        person,
        membershipStatus,
        assignedStaff);
  }

  static String requiredText(String field, String value) {
    if (value == null || value.isBlank()) {
      throw DomainException.invalidField(field, "This field is required.");
    }
    return value.strip();
  }

  static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }

  static LocalDate birthDate(LocalDate value, LocalDate today) {
    if (value == null) {
      throw DomainException.invalidField("date_of_birth", "This field is required.");
    }
    if (value.isAfter(today) || value.getYear() < OLDEST_BIRTH_YEAR) {
      throw DomainException.invalidField("date_of_birth", "The birth date is not possible.");
    }
    return value;
  }

  static double height(Double value) {
    if (value == null) {
      throw DomainException.invalidField("height_cm", "This field is required.");
    }
    if (value < MIN_HEIGHT_CM || value > MAX_HEIGHT_CM) {
      throw DomainException.invalidField("height_cm", "Height is between 100 and 250 cm.");
    }
    return value;
  }

  static Integer days(Integer value) {
    if (value != null && (value < MIN_DAYS || value > MAX_DAYS)) {
      throw DomainException.invalidField("days_per_week", "Days per week is between 1 and 7.");
    }
    return value;
  }

  static String oneOf(String field, String value, Set<String> allowed, String fallback) {
    if (value == null) {
      if (fallback == null) {
        throw DomainException.invalidField(field, "This field is required.");
      }
      return fallback;
    }
    if (!allowed.contains(value)) {
      throw DomainException.invalidField(
          field, "Choose one of: " + String.join(", ", allowed) + ".");
    }
    return value;
  }
}
