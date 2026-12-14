package com.gym.shared.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class TenantContextTest {

  @Test
  void hasNoGymUntilOneIsSet() {
    var context = new TenantContext();

    assertThat(context.gymId()).isEmpty();
  }

  @Test
  void remembersTheGymOfTheRequest() {
    var context = new TenantContext();
    UUID gym = UUID.randomUUID();

    context.use(gym);

    assertThat(context.gymId()).contains(gym);
  }
}
