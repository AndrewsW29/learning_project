package com.gym.shared.api;

import io.quarkus.security.AuthenticationFailedException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/**
 * Answers AuthenticationFailedException in the standard problem format, overriding the framework
 * default.
 */
@Provider
public class AuthenticationFailedProblemMapper
    implements ExceptionMapper<AuthenticationFailedException> {

  @Override
  public Response toResponse(AuthenticationFailedException error) {
    return ProblemExceptionMapper.respond(error);
  }
}
