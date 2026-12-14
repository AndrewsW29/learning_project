package com.gym.shared.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class GymAccessPolicyTest {

  private static final UUID GYM_A = UUID.randomUUID();
  private static final UUID GYM_B = UUID.randomUUID();

  @Test
  void memberCanReachTheirOwnGym() {
    assertThatCode(
            () -> GymAccessPolicy.check(Set.of(Roles.TRAINER), List.of(GYM_A.toString()), GYM_A))
        .doesNotThrowAnyException();
  }

  @Test
  void anotherGymLooksNotFoundNeverForbidden() {
    assertThatThrownBy(
            () -> GymAccessPolicy.check(Set.of(Roles.TRAINER), List.of(GYM_A.toString()), GYM_B))
        .isInstanceOfSatisfying(
            DomainException.class,
            e ->
                org.assertj.core.api.Assertions.assertThat(e.kind())
                    .isEqualTo(DomainException.Kind.NOT_FOUND));
  }

  @Test
  void personWithNoGymsReachesNone() {
    assertThatThrownBy(() -> GymAccessPolicy.check(Set.of(Roles.CLIENT), List.of(), GYM_A))
        .isInstanceOf(DomainException.class);
  }

  @Test
  void platformAdminReachesAnyGym() {
    assertThatCode(() -> GymAccessPolicy.check(Set.of(Roles.PLATFORM_ADMIN), List.of(), GYM_B))
        .doesNotThrowAnyException();
  }

  @Test
  void rolesAreCaseSensitive() {
    assertThatThrownBy(() -> GymAccessPolicy.check(Set.of("PLATFORM_ADMIN"), List.of(), GYM_A))
        .isInstanceOf(DomainException.class);
  }
}
