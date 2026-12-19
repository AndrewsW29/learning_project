package com.gym.training.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import com.gym.training.domain.Exercise;
import com.gym.training.domain.Program;
import com.gym.training.domain.Program.Day;
import com.gym.training.domain.Program.Draft;
import com.gym.training.domain.Program.Line;
import com.gym.training.domain.ProgramRepository;
import com.gym.training.domain.ReferenceRepository;
import com.gym.training.domain.WeeklyVolume;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProgramServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
  private static final UUID GYM = UUID.randomUUID();
  private static final UUID COACH = UUID.randomUUID();
  private static final UUID CLIENT_USER = UUID.randomUUID();
  private static final UUID CLIENT = UUID.randomUUID();
  private static final UUID BENCH = UUID.randomUUID();

  private final Map<UUID, Program> stored = new LinkedHashMap<>();
  private boolean blocked;
  private boolean styleOk = true;

  private final ProgramRepository repository =
      new ProgramRepository() {
        @Override
        public void add(Program program) {
          stored.put(program.id(), program);
        }

        @Override
        public Optional<Program> find(UUID gymId, UUID programId) {
          return Optional.ofNullable(stored.get(programId));
        }

        @Override
        public List<Program> list(
            UUID gymId, UUID callerUserId, Scope scope, Filter filter, Cursor after, int limit) {
          return scope == Scope.STAFF ? List.copyOf(stored.values()) : List.of();
        }

        @Override
        public void saveHeader(Program program) {
          stored.put(program.id(), program);
        }

        @Override
        public void replaceDays(Program program) {
          stored.put(program.id(), program);
        }

        @Override
        public Set<UUID> usableExercises(UUID gymId, Collection<UUID> ids) {
          return Set.of(BENCH);
        }

        @Override
        public Map<UUID, List<Exercise.MuscleLoad>> muscleLoads(Collection<UUID> ids) {
          return Map.of(BENCH, List.of(new Exercise.MuscleLoad(1, "primary")));
        }

        @Override
        public Optional<WeeklyVolume.Band> bandOf(UUID trainingStyleId) {
          return Optional.of(new WeeklyVolume.Band(4, 8));
        }

        @Override
        public boolean styleUsable(UUID gymId, UUID trainingStyleId) {
          return styleOk;
        }

        @Override
        public Optional<Author> authorOf(UUID gymId, UUID userId) {
          return userId.equals(COACH)
              ? Optional.of(new Author(UUID.randomUUID(), true))
              : Optional.of(new Author(UUID.randomUUID(), false));
        }
      };

  private final ReferenceRepository reference =
      new ReferenceRepository() {
        @Override
        public List<Muscle> muscles(int afterId, int limit) {
          return List.of(new Muscle(1, "chest", "Chest", "chest"));
        }

        @Override
        public List<Equipment> equipment(int afterId, int limit) {
          return List.of();
        }
      };

  private final ClientPort clients =
      new ClientPort() {
        @Override
        public boolean requireAccess(UUID clientId, UUID callerId) {
          if (!clientId.equals(CLIENT)) {
            throw DomainException.notFound("Resource not found.");
          }
          return callerId.equals(CLIENT_USER);
        }

        @Override
        public boolean requireAccessAudited(
            UUID gymId, UUID clientId, UUID callerId, String action) {
          return requireAccess(clientId, callerId);
        }

        @Override
        public boolean clearanceMissing(UUID clientId) {
          return blocked;
        }
      };

  private final ProgramService service =
      new ProgramService(repository, reference, clients, Clock.fixed(NOW, ZoneOffset.UTC));

  private static List<Day> days(int sets) {
    return List.of(
        new Day(
            UUID.randomUUID(),
            1,
            1,
            "Push",
            List.of(
                new Line(
                    UUID.randomUUID(), BENCH, 1, sets, 8, 12, 2.0, null, null, null, null, null))));
  }

  private static Draft draft(UUID client, String status) {
    return new Draft("P", client, null, null, null, 4, status, null);
  }

  @Test
  void createStoresTheProgramWithItsDaysAndVolumeFromTheStyleBand() {
    var detailed = service.create(GYM, COACH, draft(null, null), days(6));

    assertThat(stored).containsKey(detailed.program().id());
    assertThat(detailed.weeklyVolume())
        .singleElement()
        .satisfies(
            v -> {
              assertThat(v.code()).isEqualTo("chest");
              assertThat(v.sets()).isEqualTo(6.0);
            });
    var styled =
        service.create(
            GYM,
            COACH,
            new Draft("S", null, null, null, UUID.randomUUID(), 4, null, null),
            days(6));
    assertThat(styled.weeklyVolume().get(0).status()).isEqualTo("ok");
  }

  @Test
  void aTemplateNeedsNoClientAccessButAClientProgramDoes() {
    service.create(GYM, COACH, draft(null, null), days(3));

    assertThatThrownBy(() -> service.create(GYM, COACH, draft(UUID.randomUUID(), null), days(3)))
        .isInstanceOf(DomainException.class);
    assertThat(service.create(GYM, COACH, draft(CLIENT, null), days(3)).program().clientId())
        .isEqualTo(CLIENT);
  }

  @Test
  void anUnavailableTrainingStyleIsRejected() {
    styleOk = false;

    assertThatThrownBy(
            () ->
                service.create(
                    GYM,
                    COACH,
                    new Draft("S", null, null, null, UUID.randomUUID(), 4, null, null),
                    days(3)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.field()).isEqualTo("training_style_id"));
  }

  @Test
  void aFlaggedClientCannotStartAProgramUntilCleared() {
    blocked = true;
    assertThatThrownBy(() -> service.create(GYM, COACH, draft(CLIENT, "active"), days(3)))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.field()).isEqualTo("status"));
    Program draft = service.create(GYM, COACH, draft(CLIENT, null), days(3)).program();
    var activate =
        new Program.Edit(
            Change.keep(),
            Change.keep(),
            Change.keep(),
            Change.keep(),
            Change.set("active"),
            Change.keep());
    assertThatThrownBy(() -> service.update(GYM, draft.id(), COACH, activate))
        .isInstanceOf(DomainException.class);

    blocked = false;
    assertThat(service.update(GYM, draft.id(), COACH, activate).program().status())
        .isEqualTo("active");
  }

  @Test
  void aClientSeesOnlyTheirOwnProgramOnceItIsNotADraft() {
    Program draft = service.create(GYM, COACH, draft(CLIENT, null), days(3)).program();
    Program template = service.create(GYM, COACH, draft(null, null), days(3)).program();
    var activate =
        new Program.Edit(
            Change.keep(),
            Change.keep(),
            Change.keep(),
            Change.keep(),
            Change.set("active"),
            Change.keep());

    assertThatThrownBy(() -> service.get(GYM, draft.id(), CLIENT_USER))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(() -> service.get(GYM, template.id(), CLIENT_USER))
        .isInstanceOf(DomainException.class);
    service.update(GYM, draft.id(), COACH, activate);
    assertThat(service.get(GYM, draft.id(), CLIENT_USER).program().id()).isEqualTo(draft.id());
    assertThat(service.get(GYM, template.id(), COACH).program().id()).isEqualTo(template.id());
  }

  @Test
  void aClientCannotChangeTheirProgramAndAMissingOneIsNotFound() {
    Program program = service.create(GYM, COACH, draft(CLIENT, null), days(3)).program();

    assertThatThrownBy(() -> service.replaceDays(GYM, program.id(), CLIENT_USER, days(4)))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.FORBIDDEN));
    assertThatThrownBy(() -> service.get(GYM, UUID.randomUUID(), COACH))
        .isInstanceOf(DomainException.class);
    assertThat(
            service
                .replaceDays(GYM, program.id(), COACH, days(5))
                .program()
                .days()
                .get(0)
                .lines()
                .get(0)
                .sets())
        .isEqualTo(5);
  }

  @Test
  void listPicksTheScopeFromWhoIsAsking() {
    service.create(GYM, COACH, draft(null, null), days(3));
    var all = new ProgramRepository.Filter(null, null, null);

    assertThat(service.list(GYM, COACH, all, null, 10)).hasSize(1);
    assertThat(service.list(GYM, CLIENT_USER, all, null, 10)).isEmpty();
    assertThatThrownBy(
            () ->
                service.list(
                    GYM, COACH, new ProgramRepository.Filter(null, null, "live"), null, 10))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(
            () ->
                service.list(
                    GYM,
                    COACH,
                    new ProgramRepository.Filter(UUID.randomUUID(), null, null),
                    null,
                    10))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void cloningACopiesTheDaysForAClientButNotForAFlaggedOrUnknownOne() {
    Program template = service.create(GYM, COACH, draft(null, null), days(3)).program();

    var copy = service.cloneProgram(GYM, template.id(), COACH, CLIENT, " Block 1 ");
    assertThat(copy.program().clientId()).isEqualTo(CLIENT);
    assertThat(copy.program().name()).isEqualTo("Block 1");
    assertThat(copy.program().clonedFrom()).isEqualTo(template.id());
    assertThat(copy.program().days().get(0).id()).isNotEqualTo(template.days().get(0).id());
    assertThat(stored.get(template.id()).days()).isEqualTo(template.days());
    assertThat(service.cloneProgram(GYM, template.id(), COACH, null, null).program().template())
        .isTrue();

    assertThatThrownBy(
            () -> service.cloneProgram(GYM, template.id(), COACH, UUID.randomUUID(), null))
        .isInstanceOf(DomainException.class);
    blocked = true;
    assertThatThrownBy(() -> service.cloneProgram(GYM, template.id(), COACH, CLIENT, null))
        .isInstanceOfSatisfying(
            DomainException.class, e -> assertThat(e.field()).isEqualTo("client_id"));
    assertThatThrownBy(() -> service.cloneProgram(GYM, UUID.randomUUID(), COACH, null, null))
        .isInstanceOf(DomainException.class);
  }
}
