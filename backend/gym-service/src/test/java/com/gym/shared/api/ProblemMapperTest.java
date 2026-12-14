package com.gym.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.gym.shared.domain.DomainException;
import jakarta.validation.Validation;
import jakarta.validation.constraints.Min;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.Test;

class ProblemMapperTest {

  record Height(@Min(100) int cm) {}

  @Test
  void domainErrorsMapToTheirStatus() {
    assertThat(ProblemMapper.from(DomainException.badRequest("x"), "t").status()).isEqualTo(400);
    assertThat(ProblemMapper.from(DomainException.forbidden("x"), "t").status()).isEqualTo(403);
    assertThat(ProblemMapper.from(DomainException.notFound("x"), "t").status()).isEqualTo(404);
    assertThat(ProblemMapper.from(DomainException.conflict("x"), "t").status()).isEqualTo(409);
    assertThat(ProblemMapper.from(DomainException.unprocessable("x"), "t").status()).isEqualTo(422);
  }

  @Test
  void invalidFieldReturns422NamingTheField() {
    var violations =
        Validation.buildDefaultValidatorFactory().getValidator().validate(new Height(90));

    Problem problem =
        ProblemMapper.from(new jakarta.validation.ConstraintViolationException(violations), "t");

    assertThat(problem.status()).isEqualTo(422);
    assertThat(problem.errors()).extracting(Problem.FieldError::field).containsExactly("cm");
    assertThat(problem.errors()).extracting(Problem.FieldError::code).containsExactly("min");
    assertThat(problem.type()).isEqualTo("https://api.example-gym.app/problems/validation-error");
  }

  @Test
  void webErrorsKeepTheirStatus() {
    Problem problem =
        ProblemMapper.from(new NotAuthorizedException(Response.status(401).build()), "t");

    assertThat(problem.status()).isEqualTo(401);
    assertThat(problem.title()).isEqualTo("Unauthorized");
    assertThat(problem.type()).endsWith("/problems/unauthorized");
  }

  @Test
  void unexpectedFailureReturnsGenericBodyWithTraceIdAndNoInternals() {
    Problem problem =
        ProblemMapper.from(new IllegalStateException("password=secret at Db.java:42"), "trace-1");

    assertThat(problem.status()).isEqualTo(500);
    assertThat(problem.requestId()).isEqualTo("trace-1");
    assertThat(problem.detail()).doesNotContain("secret").doesNotContain("Db.java");
    assertThat(problem.type()).endsWith("/problems/internal-error");
  }

  @Test
  void securityExceptionsMapTo401And403() {
    assertThat(ProblemMapper.from(new io.quarkus.security.ForbiddenException(), "t").status())
        .isEqualTo(403);
    assertThat(ProblemMapper.from(new io.quarkus.security.UnauthorizedException(), "t").status())
        .isEqualTo(401);
    assertThat(
            ProblemMapper.from(new io.quarkus.security.AuthenticationFailedException(), "t")
                .status())
        .isEqualTo(401);
  }
}
