package com.gym.shared.api;

import io.quarkus.security.UnauthorizedException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Answers UnauthorizedException in the standard problem format, overriding the framework default.
 */
@Provider
public class UnauthorizedProblemMapper implements ExceptionMapper<UnauthorizedException> {

  @Override
  public Response toResponse(UnauthorizedException error) {
    return ProblemExceptionMapper.respond(error);
  }
}
