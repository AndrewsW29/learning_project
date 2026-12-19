package com.gym.identity.application;

import com.gym.identity.domain.User;
import com.gym.identity.domain.UserRepository;
import com.gym.shared.application.CurrentUser;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;

/** Changing my own name, phone, language and display units. */
@ApplicationScoped
public class UpdateProfile {

  private final UserRepository users;
  private final Clock clock;

  @Inject
  public UpdateProfile(UserRepository users) {
    this(users, Clock.systemUTC());
  }

  UpdateProfile(UserRepository users, Clock clock) {
    this.users = users;
    this.clock = clock;
  }

  public User apply(String subject, User.ProfileChange change) {
    User me = users.findBySubject(subject).orElseThrow(CurrentUser::unknown);
    return users.save(me.update(change, clock.instant()));
  }
}
