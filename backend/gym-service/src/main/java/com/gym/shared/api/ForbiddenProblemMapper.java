package com.gym.shared.api;

import io.quarkus.security.ForbiddenException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Answers ForbiddenException in the standard problem format, overriding the framework default. */
@Provider
public class ForbiddenProblemMapper implements ExceptionMapper<ForbiddenException> {

  @Override
  public Response toResponse(ForbiddenException error) {
    return ProblemExceptionMapper.respond(error);
  }
}
