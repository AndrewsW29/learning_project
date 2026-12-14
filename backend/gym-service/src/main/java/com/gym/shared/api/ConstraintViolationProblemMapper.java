package com.gym.shared.api;

import jakarta.validation.ConstraintViolationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Invalid fields answer 422 with the field list, overriding the framework default of 400. */
@Provider
public class ConstraintViolationProblemMapper
    implements ExceptionMapper<ConstraintViolationException> {

  @Override
  public Response toResponse(ConstraintViolationException error) {
    return ProblemExceptionMapper.respond(error);
  }
}
