package com.gym.client.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ScreeningTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

  private static Map<String, Object> allNo() {
    Map<String, Object> answers = new HashMap<>();
    Screening.PAR_Q_QUESTIONS.forEach(q -> answers.put(q, false));
    return answers;
  }

  private static Screening submit(Map<String, Object> answers, Instant signedAt, String name) {
    return Screening.submit(
        UUID.randomUUID(), UUID.randomUUID(), null, answers, signedAt, name, NOW);
  }

  private static void assertInvalid(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.field()).isEqualTo(field));
  }

  @Test
  void allNoNeedsNoClearanceAndKeepsEveryAnswer() {
    Screening s = submit(allNo(), NOW.minusSeconds(60), " Chris ");

    assertThat(s.screeningType()).isEqualTo("par_q_plus");
    assertThat(s.anyYes()).isFalse();
    assertThat(s.clearanceRequired()).isFalse();
    assertThat(s.blocksTraining()).isFalse();
    assertThat(s.answers()).hasSize(7);
    assertThat(s.signedName()).isEqualTo("Chris");
  }

  @Test
  void anyYesRequiresClearanceAndBlocksTraining() {
    Map<String, Object> answers = allNo();
    answers.put("q5_bone_joint", true);

    Screening s = submit(answers, NOW, "Chris");

    assertThat(s.anyYes()).isTrue();
    assertThat(s.clearanceRequired()).isTrue();
    assertThat(s.blocksTraining()).isTrue();
    assertThat(s.answers().get("q5_bone_joint")).isTrue();
    assertThat(s.answers().get("q1_heart_condition")).isFalse();
  }

  @Test
  void everyQuestionMustBeAnsweredWithYesOrNo() {
    Map<String, Object> missing = allNo();
    missing.remove("q3_chest_pain_rest");
    Map<String, Object> text = allNo();
    text.put("q2_chest_pain_activity", "no");
    Map<String, Object> unknown = allNo();
    unknown.put("q99", true);

    assertInvalid(() -> submit(missing, NOW, "C"), "answers");
    assertInvalid(() -> submit(text, NOW, "C"), "answers");
    assertInvalid(() -> submit(unknown, NOW, "C"), "answers");
    assertInvalid(() -> submit(null, NOW, "C"), "answers");
    assertInvalid(() -> submit(Map.of(), NOW, "C"), "answers");
  }

  @Test
  void theSignatureNeedsANameAndAPastDate() {
    assertInvalid(() -> submit(allNo(), NOW, " "), "signed_name");
    assertInvalid(() -> submit(allNo(), NOW, null), "signed_name");
    assertInvalid(() -> submit(allNo(), null, "C"), "signed_at");
    assertInvalid(() -> submit(allNo(), NOW.plusSeconds(3600), "C"), "signed_at");
    assertThat(submit(allNo(), NOW.plusSeconds(60), "C").signedAt()).isEqualTo(NOW.plusSeconds(60));
  }

  @Test
  void aCustomScreeningNeverRequiresClearance() {
    Screening s =
        Screening.submit(
            UUID.randomUUID(), UUID.randomUUID(), "custom", Map.of("q", true), NOW, "C", NOW);

    assertThat(s.anyYes()).isTrue();
    assertThat(s.clearanceRequired()).isFalse();
    assertInvalid(
        () ->
            Screening.submit(
                UUID.randomUUID(), UUID.randomUUID(), "mystery", allNo(), NOW, "C", NOW),
        "screening_type");
  }

  private static Screening flagged() {
    Map<String, Object> answers = allNo();
    answers.put("q4_dizziness", true);
    return submit(answers, NOW, "Chris");
  }

  @Test
  void clearanceIsRecordedOnceWithWhoAndWhen() {
    Screening cleared = flagged().recordClearance("  Dr Lee  ", null, NOW.plusSeconds(5));

    assertThat(cleared.clearanceNote()).isEqualTo("Dr Lee");
    assertThat(cleared.clearanceRecordedAt()).isEqualTo(NOW.plusSeconds(5));
    assertThat(cleared.blocksTraining()).isFalse();
    assertThat(flagged().recordClearance("Dr", NOW.minusSeconds(3600), NOW).clearanceRecordedAt())
        .isEqualTo(NOW.minusSeconds(3600));
  }

  @Test
  void clearanceNeedsDetailsAndCannotBeRepeatedOrBeInTheFuture() {
    Screening cleared = flagged().recordClearance("Dr Lee", null, NOW);

    assertInvalid(() -> flagged().recordClearance(" ", null, NOW), "clearance_note");
    assertInvalid(() -> flagged().recordClearance(null, null, NOW), "clearance_note");
    assertInvalid(
        () -> flagged().recordClearance("Dr", NOW.plusSeconds(3600), NOW), "clearance_recorded_at");
    assertThatThrownBy(() -> cleared.recordClearance("Again", null, NOW))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.CONFLICT));
    assertThatThrownBy(() -> submit(allNo(), NOW, "C").recordClearance("x", null, NOW))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.CONFLICT));
  }
}
