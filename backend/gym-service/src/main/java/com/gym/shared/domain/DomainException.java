package com.gym.shared.domain;

/** Business error with a kind that the API layer maps to an HTTP status. */
public class DomainException extends RuntimeException {

  /** What went wrong, independent of any transport. */
  public enum Kind {
    BAD_REQUEST,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    UNPROCESSABLE
  }

  private final Kind kind;
  private final String field;

  protected DomainException(Kind kind, String message) {
    this(kind, message, null);
  }

  protected DomainException(Kind kind, String message, String field) {
    super(message);
    this.kind = kind;
    this.field = field;
  }

  /** The request field that was wrong, or null when the failure is not about one field. */
  public String field() {
    return field;
  }

  /** A 422 that names the field, so clients can show the message next to it. */
  public static DomainException invalidField(String field, String message) {
    return new DomainException(Kind.UNPROCESSABLE, message, field);
  }

  public Kind kind() {
    return kind;
  }

  public static DomainException badRequest(String message) {
    return new DomainException(Kind.BAD_REQUEST, message);
  }

  public static DomainException forbidden(String message) {
    return new DomainException(Kind.FORBIDDEN, message);
  }

  public static DomainException notFound(String message) {
    return new DomainException(Kind.NOT_FOUND, message);
  }

  public static DomainException conflict(String message) {
    return new DomainException(Kind.CONFLICT, message);
  }

  public static DomainException unprocessable(String message) {
    return new DomainException(Kind.UNPROCESSABLE, message);
  }
}
