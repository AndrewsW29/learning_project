package com.gym.shared.api;

import com.gym.shared.api.Problem.FieldError;
import com.gym.shared.domain.DomainException;
import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.WebApplicationException;
import java.util.List;

/** Turns any failure into a {@link Problem}; unknown failures never leak internals. */
public final class ProblemMapper {

  private static final int BAD_REQUEST = 400;
  private static final int UNAUTHORIZED = 401;
  private static final int FORBIDDEN = 403;
  private static final int NOT_FOUND = 404;
  private static final int CONFLICT = 409;
  private static final int UNPROCESSABLE = 422;
  private static final int TOO_MANY_REQUESTS = 429;
  private static final int SERVER_ERROR = 500;
  private static final String TYPE_BASE = "https://api.example-gym.app/problems/";
  private static final String GENERIC_DETAIL =
      "Something went wrong. Try again, and quote the trace id if it keeps happening.";

  private ProblemMapper() {}

  public static Problem from(Throwable error, String traceId) {
    if (error instanceof DomainException domain) {
      return fromDomain(domain, traceId);
    }
    if (error instanceof ConstraintViolationException violations) {
      return fromViolations(violations, traceId);
    }
    if (error instanceof io.quarkus.security.ForbiddenException) {
      return problem(
          FORBIDDEN, title(FORBIDDEN), "You are not allowed to do this.", traceId, List.of());
    }
    if (error instanceof io.quarkus.security.UnauthorizedException
        || error instanceof io.quarkus.security.AuthenticationFailedException) {
      return problem(
          UNAUTHORIZED, title(UNAUTHORIZED), "Sign in again to continue.", traceId, List.of());
    }
    if (error instanceof WebApplicationException web
        && web.getResponse().getStatus() < SERVER_ERROR) {
      int status = web.getResponse().getStatus();
      return problem(status, title(status), web.getMessage(), traceId, List.of());
    }
    return problem(SERVER_ERROR, "Internal server error", GENERIC_DETAIL, traceId, List.of());
  }

  private static Problem fromDomain(DomainException error, String traceId) {
    int status =
        switch (error.kind()) {
          case BAD_REQUEST -> BAD_REQUEST;
          case FORBIDDEN -> FORBIDDEN;
          case NOT_FOUND -> NOT_FOUND;
          case CONFLICT -> CONFLICT;
          case UNPROCESSABLE -> UNPROCESSABLE;
        };
    List<FieldError> fields =
        error.field() == null
            ? List.of()
            : List.of(new FieldError(error.field(), "invalid", error.getMessage()));
    return problem(status, title(status), error.getMessage(), traceId, fields);
  }

  private static Problem fromViolations(ConstraintViolationException error, String traceId) {
    List<FieldError> fields =
        error.getConstraintViolations().stream()
            .map(
                v ->
                    new FieldError(
                        lastNode(v.getPropertyPath().toString()),
                        code(
                            v.getConstraintDescriptor()
                                .getAnnotation()
                                .annotationType()
                                .getSimpleName()),
                        v.getMessage()))
            .sorted(java.util.Comparator.comparing(FieldError::field))
            .toList();
    return problem(UNPROCESSABLE, title(UNPROCESSABLE), "A field is not valid.", traceId, fields);
  }

  private static String code(String constraint) {
    return constraint.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(java.util.Locale.ROOT);
  }

  private static String lastNode(String path) {
    int dot = path.lastIndexOf('.');
    return dot < 0 ? path : path.substring(dot + 1);
  }

  private static Problem problem(
      int status, String title, String detail, String traceId, List<FieldError> errors) {
    return new Problem(TYPE_BASE + slug(status), title, status, detail, traceId, errors);
  }

  private static String slug(int status) {
    return switch (status) {
      case BAD_REQUEST -> "bad-request";
      case UNAUTHORIZED -> "unauthorized";
      case FORBIDDEN -> "forbidden";
      case NOT_FOUND -> "not-found";
      case CONFLICT -> "conflict";
      case UNPROCESSABLE -> "validation-error";
      case TOO_MANY_REQUESTS -> "rate-limited";
      case SERVER_ERROR -> "internal-error";
      default -> "request-failed";
    };
  }

  private static String title(int status) {
    return switch (status) {
      case BAD_REQUEST -> "Bad request";
      case UNAUTHORIZED -> "Unauthorized";
      case FORBIDDEN -> "Forbidden";
      case NOT_FOUND -> "Not found";
      case CONFLICT -> "Conflict";
      case UNPROCESSABLE -> "Unprocessable";
      case TOO_MANY_REQUESTS -> "Too many requests";
      default -> "Request failed";
    };
  }
}
