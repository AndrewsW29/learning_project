package com.gym.shared.api;

import com.gym.shared.infrastructure.TokenBucketLimiter;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerRequestFilter;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.Provider;
import java.time.Clock;
import java.util.List;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Limits requests per caller and sends rate-limit headers on every response. */
@Provider
public class RateLimitFilter implements ContainerRequestFilter, ContainerResponseFilter {

  private static final int TOO_MANY_REQUESTS = 429;
  private static final String DECISION = "gym.rateLimit.decision";

  private final TokenBucketLimiter limiter;

  public RateLimitFilter(
      @ConfigProperty(name = "gym.rate-limit.requests", defaultValue = "300") int requests,
      @ConfigProperty(name = "gym.rate-limit.window-seconds", defaultValue = "60") long window) {
    this.limiter = new TokenBucketLimiter(requests, window, Clock.systemUTC());
  }

  @Override
  public void filter(ContainerRequestContext request) {
    var principal = request.getSecurityContext().getUserPrincipal();
    String forwarded = request.getHeaderString("X-Forwarded-For");
    String key =
        principal != null ? principal.getName() : forwarded != null ? forwarded : "anonymous";
    var decision = limiter.tryAcquire(key);
    request.setProperty(DECISION, decision);
    if (!decision.allowed()) {
      Problem problem =
          new Problem(
              "https://api.example-gym.app/problems/rate-limited",
              "Too many requests",
              TOO_MANY_REQUESTS,
              "Too many requests, try again in a moment.",
              null,
              List.of());
      request.abortWith(
          Response.status(TOO_MANY_REQUESTS)
              .type("application/problem+json")
              .header("Retry-After", decision.retryAfterSeconds())
              .entity(problem)
              .build());
    }
  }

  @Override
  public void filter(ContainerRequestContext request, ContainerResponseContext response) {
    if (request.getProperty(DECISION) instanceof TokenBucketLimiter.Decision decision) {
      response.getHeaders().putSingle("X-RateLimit-Limit", decision.limit());
      response.getHeaders().putSingle("X-RateLimit-Remaining", decision.remaining());
    }
  }
}
