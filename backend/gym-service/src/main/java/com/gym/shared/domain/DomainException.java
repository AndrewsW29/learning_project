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

  protected DomainException(Kind kind, String message) {
    super(message);
    this.kind = kind;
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
