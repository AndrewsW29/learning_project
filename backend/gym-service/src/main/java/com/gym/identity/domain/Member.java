package com.gym.identity.domain;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

/** A person's membership in one gym, with who they are. */
public record Member(
    UUID id,
    UUID gymId,
    UUID userId,
    String role,
    String status,
    Instant joinedAt,
    Instant endedAt,
    Instant createdAt,
    Instant updatedAt,
    String email,
    String fullName,
    String preferredName,
    String phone) {

  public static final String CLIENT = "client";
  public static final String ENDED = "ended";

  private static final Set<String> STAFF_ROLES = Set.of("gym_admin", "trainer", "nutritionist");
  private static final Set<String> STATUSES = Set.of("invited", "active", "paused", ENDED);

  /** What a gym admin may change; null keeps the current value. */
  public record Change(String role, String status, Instant endedAt) {}

  /** The role of someone being invited: clients are created with their profile, not invited. */
  public static String staffRole(String role) {
    if (CLIENT.equals(role)) {
      throw DomainException.invalidField("role", "Add clients from the Clients page.");
    }
    if (role == null || !STAFF_ROLES.contains(role)) {
      throw DomainException.invalidField("role", "The role is gym_admin, trainer or nutritionist.");
    }
    return role;
  }

  public static String emailOf(String value) {
    String email = value == null ? "" : value.strip().toLowerCase(java.util.Locale.ROOT);
    if (email.isEmpty()) {
      throw DomainException.invalidField("email", "Enter an email address.");
    }
    return email;
  }

  public static String statusOf(String value) {
    if (value != null && !STATUSES.contains(value)) {
      throw DomainException.invalidField(
          "status", "The status is invited, active, paused or ended.");
    }
    return value;
  }

  public Member change(Change change, Instant now) {
    String newRole = role;
    if (change.role() != null && !change.role().equals(role)) {
      if (CLIENT.equals(role)) {
        throw DomainException.invalidField("role", "A client cannot become staff.");
      }
      newRole = staffRole(change.role());
    }
    String newStatus = statusOf(change.status() == null ? status : change.status());
    Instant newEnded = ENDED.equals(newStatus) ? endDate(change, now) : null;
    return new Member(
        id,
        gymId,
        userId,
        newRole,
        newStatus,
        joinedAt,
        newEnded,
        createdAt,
        now,
        email,
        fullName,
        preferredName,
        phone);
  }

  private Instant endDate(Change change, Instant now) {
    if (change.endedAt() != null) {
      return change.endedAt();
    }
    return endedAt != null ? endedAt : now;
  }
}
