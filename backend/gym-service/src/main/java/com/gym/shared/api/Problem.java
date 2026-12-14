package com.gym.shared.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/** RFC 9457 error body used by every endpoint (application/problem+json), as in openapi.yaml. */
public record Problem(
    String type,
    String title,
    int status,
    String detail,
    @JsonProperty("request_id") String requestId,
    List<FieldError> errors) {

  /** One invalid field. */
  public record FieldError(String field, String code, String message) {}
}
