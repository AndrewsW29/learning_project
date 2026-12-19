package com.gym.training.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Program.Day;
import com.gym.training.domain.Program.Draft;
import com.gym.training.domain.Program.Edit;
import com.gym.training.domain.Program.Line;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProgramTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();
  private static final UUID EX = UUID.randomUUID();
  private static final Set<UUID> USABLE = Set.of(EX);

  private static Program template(Integer weeks) {
    return Program.create(
        GYM, null, new Draft("Push", null, null, null, null, weeks, null, null), NOW);
  }

  private static Line line(int position, int sets, Integer min, Integer max, Double rir) {
    return new Line(
        UUID.randomUUID(), EX, position, sets, min, max, rir, 90, null, null, Map.of(), null);
  }

  private static Day day(int week, int dayNo, String label, Line... lines) {
    return new Day(UUID.randomUUID(), week, dayNo, label, List.of(lines));
  }

  private static void assertInvalid(Runnable action, String field) {
    assertThatThrownBy(action::run)
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.field()).isEqualTo(field));
  }

  private static Edit nothing() {
    return new Edit(
        Change.keep(), Change.keep(), Change.keep(), Change.keep(), Change.keep(), Change.keep());
  }

  @Test
  void aProgramWithNoClientIsADraftTemplate() {
    Program p = template(4);

    assertThat(p.template()).isTrue();
    assertThat(p.status()).isEqualTo("draft");
    assertThat(p.clientId()).isNull();
    assertThat(p.days()).isEmpty();
  }

  @Test
  void aClientProgramIsNotATemplateAndTheFlagMustAgree() {
    UUID client = UUID.randomUUID();
    Program p =
        Program.create(GYM, null, new Draft("P", client, null, null, null, null, null, null), NOW);

    assertThat(p.template()).isFalse();
    assertInvalid(
        () ->
            Program.create(
                GYM, null, new Draft("P", client, true, null, null, null, null, null), NOW),
        "is_template");
    assertInvalid(
        () ->
            Program.create(
                GYM, null, new Draft("P", null, false, null, null, null, null, null), NOW),
        "is_template");
  }

  @Test
  void theHeaderIsChecked() {
    assertInvalid(
        () ->
            Program.create(
                GYM, null, new Draft(" ", null, null, null, null, null, null, null), NOW),
        "name");
    assertInvalid(
        () ->
            Program.create(
                GYM, null, new Draft("P", null, null, "dance", null, null, null, null), NOW),
        "goal_type");
    assertInvalid(
        () -> Program.create(GYM, null, new Draft("P", null, null, null, null, 0, null, null), NOW),
        "weeks");
    assertInvalid(
        () ->
            Program.create(GYM, null, new Draft("P", null, null, null, null, 53, null, null), NOW),
        "weeks");
    assertInvalid(
        () ->
            Program.create(
                GYM, null, new Draft("P", null, null, null, null, null, "live", null), NOW),
        "status");
  }

  @Test
  void changeKeepsWhatIsNotSentAndChecksWhatIs() {
    Program p = template(4);

    Program changed =
        p.change(
            new Edit(
                Change.set("New"),
                Change.keep(),
                Change.keep(),
                Change.set(8),
                Change.set("archived"),
                Change.keep()),
            NOW.plusSeconds(1));

    assertThat(changed.name()).isEqualTo("New");
    assertThat(changed.weeks()).isEqualTo(8);
    assertThat(changed.status()).isEqualTo("archived");
    assertThat(p.change(nothing(), NOW).name()).isEqualTo("Push");
    assertInvalid(
        () ->
            p.change(
                new Edit(
                    Change.set(" "),
                    Change.keep(),
                    Change.keep(),
                    Change.keep(),
                    Change.keep(),
                    Change.keep()),
                NOW),
        "name");
  }

  @Test
  void validDaysAreStoredInOrder() {
    Program p =
        template(4)
            .withDays(
                List.of(day(1, 1, "Push", line(1, 3, 8, 12, 2.0), line(2, 3, null, null, null))),
                USABLE,
                NOW);

    assertThat(p.days()).hasSize(1);
    assertThat(p.exerciseIds()).containsExactly(EX);
    assertThat(p.isActive()).isFalse();
  }

  @Test
  void everyBrokenRuleIsReportedOnTheDaysField() {
    Program p = template(2);
    for (Day bad :
        List.of(
            day(1, 8, "Push"),
            day(1, 0, "Push"),
            day(1, 1, " "),
            day(3, 1, "Late"),
            day(0, 1, "Early"),
            day(1, 1, "X", line(1, 0, null, null, null)),
            day(1, 1, "X", line(0, 3, null, null, null)),
            day(1, 1, "X", line(1, 3, 12, 8, null)),
            day(1, 1, "X", line(1, 3, 0, 8, null)),
            day(1, 1, "X", line(1, 3, null, null, 6.0)),
            day(1, 1, "X", line(1, 3, null, null, -1.0)),
            day(1, 1, "X", line(1, 3, null, null, null), line(1, 3, null, null, null)))) {
      assertInvalid(() -> p.withDays(List.of(bad), USABLE, NOW), "days");
    }
    assertInvalid(() -> p.withDays(List.of(day(1, 1, "A"), day(1, 1, "B")), USABLE, NOW), "days");
    assertInvalid(
        () ->
            p.withDays(
                List.of(
                    day(
                        1,
                        1,
                        "A",
                        new Line(
                            UUID.randomUUID(),
                            UUID.randomUUID(),
                            1,
                            3,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null))),
                USABLE,
                NOW),
        "days");
    assertInvalid(
        () ->
            p.withDays(
                List.of(
                    day(
                        1,
                        1,
                        "A",
                        new Line(
                            UUID.randomUUID(),
                            EX,
                            1,
                            3,
                            null,
                            null,
                            null,
                            -5,
                            null,
                            null,
                            null,
                            null))),
                USABLE,
                NOW),
        "days");
  }

  @Test
  void aProgramWithoutAWeekCountAcceptsAnyWeek() {
    assertThat(template(null).withDays(List.of(day(9, 1, "Late")), USABLE, NOW).days()).hasSize(1);
  }

  @Test
  void cloningCopiesTheDaysWithNewIdsAsADraft() {
    Program p =
        template(4).withDays(List.of(day(1, 1, "Push", line(1, 3, 8, 12, 2.0))), USABLE, NOW);
    UUID client = UUID.randomUUID();

    Program copy = p.cloneFor(client, null, null, NOW);

    assertThat(copy.id()).isNotEqualTo(p.id());
    assertThat(copy.clientId()).isEqualTo(client);
    assertThat(copy.template()).isFalse();
    assertThat(copy.clonedFrom()).isEqualTo(p.id());
    assertThat(copy.status()).isEqualTo("draft");
    assertThat(copy.days().get(0).id()).isNotEqualTo(p.days().get(0).id());
    assertThat(copy.days().get(0).lines().get(0).exerciseId()).isEqualTo(EX);
    assertThat(p.cloneFor(null, " Mine ", null, NOW).name()).isEqualTo("Mine");
    assertThat(p.cloneFor(null, null, null, NOW).template()).isTrue();
  }
}
