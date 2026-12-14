package com.gym.shared.api;

import io.opentelemetry.api.trace.Span;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.UUID;
import org.jboss.logging.Logger;

/** Single place where failures become HTTP responses. */
@Provider
public class ProblemExceptionMapper implements ExceptionMapper<Throwable> {

  static Response respond(Throwable error) {
    String traceId = currentTraceId();
    Problem problem = ProblemMapper.from(error, traceId);
    if (problem.status() >= Response.Status.INTERNAL_SERVER_ERROR.getStatusCode()) {
      LOG.errorf(error, "Unexpected failure, trace id %s", traceId);
    }
    return Response.status(problem.status()).type(PROBLEM_JSON).entity(problem).build();
  }

  private static final Logger LOG = Logger.getLogger(ProblemExceptionMapper.class);
  private static final String PROBLEM_JSON = "application/problem+json";

  @Override
  public Response toResponse(Throwable error) {
    return respond(error);
  }

  private static String currentTraceId() {
    var context = Span.current().getSpanContext();
    return context.isValid() ? context.getTraceId() : UUID.randomUUID().toString();
  }
}
