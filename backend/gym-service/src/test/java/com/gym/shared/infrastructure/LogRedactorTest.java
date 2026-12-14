package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LogRedactorTest {

  @Test
  void masksEmailsAndHealthValues() {
    String masked = LogRedactor.mask("client ana@example.com weight=84.7, height: 178 ok");

    assertThat(masked)
        .doesNotContain("ana@example.com")
        .doesNotContain("84.7")
        .doesNotContain("178");
    assertThat(masked).contains("ok");
  }

  @Test
  void leavesHarmlessTextAlone() {
    assertThat(LogRedactor.mask("session started")).isEqualTo("session started");
    assertThat(LogRedactor.mask(null)).isNull();
  }
}
