package com.gym.identity.domain;

import com.gym.shared.domain.Change;
import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** A person with an account. Email comes from the identity provider and never changes here. */
public record User(
    UUID id,
    String email,
    String fullName,
    String preferredName,
    String phone,
    String locale,
    String displayUnits,
    Instant createdAt,
    Instant updatedAt) {

  private static final Set<String> UNITS = Set.of("metric", "imperial");
  private static final Pattern LOCALE = Pattern.compile("^[a-z]{2,3}(-[A-Z]{2})?$");

  /** What a person may change. Each field says whether it was sent, so null can clear it. */
  public record ProfileChange(
      Change<String> fullName,
      Change<String> preferredName,
      Change<String> phone,
      Change<String> locale,
      Change<String> displayUnits) {}

  public User update(ProfileChange change, Instant now) {
    String newName = change.fullName().or(fullName);
    if (newName == null || newName.isBlank()) {
      throw DomainException.invalidField("full_name", "The name cannot be empty.");
    }
    String newLocale = change.locale().or(locale);
    if (newLocale == null || !LOCALE.matcher(newLocale).matches()) {
      throw DomainException.invalidField("locale", "The language is a code such as en or en-US.");
    }
    String newUnits = change.displayUnits().or(displayUnits);
    if (newUnits != null && !UNITS.contains(newUnits)) {
      throw DomainException.invalidField("display_units", "The units are metric or imperial.");
    }
    return new User(
        id,
        email,
        newName.strip(),
        blankToNull(change.preferredName().or(preferredName)),
        blankToNull(change.phone().or(phone)),
        newLocale,
        newUnits,
        createdAt,
        now);
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
