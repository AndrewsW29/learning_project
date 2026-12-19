package com.gym.client.domain;

import com.gym.shared.domain.DomainException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A health questionnaire a client signed. Any "yes" on the PAR-Q+ means a professional must clear
 * them.
 */
public record Screening(
    UUID id,
    UUID gymId,
    UUID clientId,
    String screeningType,
    Map<String, Boolean> answers,
    boolean anyYes,
    boolean clearanceRequired,
    Instant clearanceRecordedAt,
    String clearanceNote,
    Instant signedAt,
    String signedName,
    Instant createdAt) {

  public static final String PAR_Q_PLUS = "par_q_plus";
  public static final String CUSTOM = "custom";

  /** The PAR-Q+ questions; every one must be answered. */
  public static final List<String> PAR_Q_QUESTIONS =
      List.of(
          "q1_heart_condition",
          "q2_chest_pain_activity",
          "q3_chest_pain_rest",
          "q4_dizziness",
          "q5_bone_joint",
          "q6_blood_pressure_drug",
          "q7_other_reason");

  /** A phone clock may run a little ahead of ours. */
  private static final Duration CLOCK_SKEW = Duration.ofMinutes(5);

  /** Checks the submission and decides whether clearance is needed. */
  public static Screening submit(
      UUID gymId,
      UUID clientId,
      String type,
      Map<String, Object> rawAnswers,
      Instant signedAt,
      String signedName,
      Instant now) {
    String screeningType = type == null ? PAR_Q_PLUS : type;
    if (!PAR_Q_PLUS.equals(screeningType) && !CUSTOM.equals(screeningType)) {
      throw DomainException.invalidField("screening_type", "The type is par_q_plus or custom.");
    }
    Map<String, Boolean> answers = answers(screeningType, rawAnswers);
    if (signedName == null || signedName.isBlank()) {
      throw DomainException.invalidField("signed_name", "Sign with your name.");
    }
    if (signedAt == null || signedAt.isAfter(now.plus(CLOCK_SKEW))) {
      throw DomainException.invalidField(
          "signed_at", "The signature date cannot be in the future.");
    }
    boolean anyYes = answers.containsValue(Boolean.TRUE);
    return new Screening(
        UUID.randomUUID(),
        gymId,
        clientId,
        screeningType,
        answers,
        anyYes,
        PAR_Q_PLUS.equals(screeningType) && anyYes,
        null,
        null,
        signedAt,
        signedName.strip(),
        now);
  }

  private static Map<String, Boolean> answers(String type, Map<String, Object> raw) {
    if (raw == null || raw.isEmpty()) {
      throw DomainException.invalidField("answers", "Answer every question.");
    }
    Map<String, Boolean> answers = new LinkedHashMap<>();
    for (Map.Entry<String, Object> entry : raw.entrySet()) {
      if (!(entry.getValue() instanceof Boolean yes)) {
        throw DomainException.invalidField(
            "answers", "Answer " + entry.getKey() + " with yes or no.");
      }
      answers.put(entry.getKey(), yes);
    }
    if (PAR_Q_PLUS.equals(type)) {
      for (String question : PAR_Q_QUESTIONS) {
        if (!answers.containsKey(question)) {
          throw DomainException.invalidField("answers", "Answer " + question + ".");
        }
      }
      for (String key : answers.keySet()) {
        if (!PAR_Q_QUESTIONS.contains(key)) {
          throw DomainException.invalidField("answers", "Unknown question " + key + ".");
        }
      }
    }
    return Map.copyOf(answers);
  }

  /**
   * Records that a professional cleared the client. Once only; a clean screening has nothing to
   * clear.
   */
  public Screening recordClearance(String note, Instant recordedAt, Instant now) {
    if (!clearanceRequired) {
      throw DomainException.conflict("This screening did not need clearance.");
    }
    if (clearanceRecordedAt != null) {
      throw DomainException.conflict("Clearance was already recorded for this screening.");
    }
    if (note == null || note.isBlank()) {
      throw DomainException.invalidField("clearance_note", "Say who cleared the client.");
    }
    if (recordedAt != null && recordedAt.isAfter(now.plus(CLOCK_SKEW))) {
      throw DomainException.invalidField(
          "clearance_recorded_at", "The clearance date cannot be in the future.");
    }
    return new Screening(
        id,
        gymId,
        clientId,
        screeningType,
        answers,
        anyYes,
        clearanceRequired,
        recordedAt == null ? now : recordedAt,
        note.strip(),
        signedAt,
        signedName,
        createdAt);
  }

  /** Whether this screening still blocks training. */
  public boolean blocksTraining() {
    return clearanceRequired && clearanceRecordedAt == null;
  }
}
