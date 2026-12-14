package com.gym.shared.application;

import com.gym.shared.domain.DomainException;
import java.util.UUID;

/** Port: who is the person behind the token subject? */
public interface CurrentUser {

  /** The user id for this token subject, or a 401-style failure when the person is unknown. */
  UUID idFor(String subject);

  static DomainException unknown() {
    return DomainException.forbidden("Your account is not set up in this service.");
  }
}
