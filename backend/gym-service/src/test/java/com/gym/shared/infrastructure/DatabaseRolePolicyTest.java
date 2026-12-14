package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DatabaseRolePolicyTest {

  @Test
  void aPlainRoleIsSafe() {
    assertThat(DatabaseRolePolicy.isSafe(false, false)).isTrue();
  }

  @Test
  void aSuperuserBypassesRowLevelSecurity() {
    assertThat(DatabaseRolePolicy.isSafe(true, false)).isFalse();
  }

  @Test
  void aRoleWithBypassRlsIsUnsafe() {
    assertThat(DatabaseRolePolicy.isSafe(false, true)).isFalse();
  }
}
