package com.gym.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DomainExceptionTest {

  @Test
  void eachFactoryCarriesItsKindAndMessage() {
    assertThat(DomainException.badRequest("a").kind()).isEqualTo(DomainException.Kind.BAD_REQUEST);
    assertThat(DomainException.forbidden("a").kind()).isEqualTo(DomainException.Kind.FORBIDDEN);
    assertThat(DomainException.notFound("a").kind()).isEqualTo(DomainException.Kind.NOT_FOUND);
    assertThat(DomainException.conflict("a").kind()).isEqualTo(DomainException.Kind.CONFLICT);
    assertThat(DomainException.unprocessable("a").kind())
        .isEqualTo(DomainException.Kind.UNPROCESSABLE);
    assertThat(DomainException.conflict("already exists")).hasMessage("already exists");
  }
}
