package com.gym.identity.domain;

import com.gym.shared.domain.DomainException;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** A tenant: the gym that owns every other record. */
public record Gym(
    UUID id,
    String name,
    String slug,
    String timezone,
    String countryCode,
    String defaultUnits,
    Map<String, Object> settings,
    Instant createdAt,
    Instant updatedAt) {

  private static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");
  private static final Pattern COUNTRY = Pattern.compile("^[A-Z]{2}$");
  private static final Set<String> UNITS = Set.of("metric", "imperial");
  private static final String DEFAULT_TIMEZONE = "UTC";
  private static final String DEFAULT_UNITS = "metric";

  /** A new gym; omitted timezone, units and settings take their defaults. */
  public static Gym open(
      String name,
      String slug,
      String timezone,
      String countryCode,
      String defaultUnits,
      Map<String, Object> settings,
      Instant now) {
    requireName(name);
    if (slug == null || !SLUG.matcher(slug).matches()) {
      throw DomainException.unprocessable("The slug uses lowercase letters, digits and dashes.");
    }
    return new Gym(
        UUID.randomUUID(),
        name.strip(),
        slug,
        checkedTimezone(timezone == null ? DEFAULT_TIMEZONE : timezone),
        checkedCountry(countryCode),
        checkedUnits(defaultUnits == null ? DEFAULT_UNITS : defaultUnits),
        settings == null ? Map.of() : Map.copyOf(settings),
        now,
        now);
  }

  /** Returns the gym with the given fields changed; null keeps the current value. */
  public Gym change(
      String newName,
      String newTimezone,
      String newCountry,
      String newUnits,
      Map<String, Object> newSettings,
      Instant now) {
    if (newName != null) {
      requireName(newName);
    }
    return new Gym(
        id,
        newName == null ? name : newName.strip(),
        slug,
        newTimezone == null ? timezone : checkedTimezone(newTimezone),
        newCountry == null ? countryCode : checkedCountry(newCountry),
        newUnits == null ? defaultUnits : checkedUnits(newUnits),
        newSettings == null ? settings : Map.copyOf(newSettings),
        createdAt,
        now);
  }

  private static void requireName(String name) {
    if (name == null || name.isBlank()) {
      throw DomainException.unprocessable("The gym needs a name.");
    }
  }

  private static String checkedTimezone(String value) {
    try {
      ZoneId.of(value);
      return value;
    } catch (DateTimeException e) {
      throw DomainException.unprocessable("The time zone is not known.");
    }
  }

  private static String checkedCountry(String value) {
    if (value != null && !COUNTRY.matcher(value).matches()) {
      throw DomainException.unprocessable("The country is a two-letter code such as US.");
    }
    return value;
  }

  private static String checkedUnits(String value) {
    if (!UNITS.contains(value)) {
      throw DomainException.unprocessable("The units are metric or imperial.");
    }
    return value;
  }
}
