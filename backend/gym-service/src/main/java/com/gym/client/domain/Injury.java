package com.gym.client.domain;

import com.gym.shared.domain.DomainException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

/**
 * An injury of a client. While it is not resolved, exercises that load it are hidden or flagged.
 */
public record Injury(
    UUID id,
    UUID gymId,
    UUID clientId,
    BodyRegion region,
    String side,
    InjuryStatus status,
    String notes,
    LocalDate startedOn,
    LocalDate resolvedOn,
    Instant createdAt,
    Instant updatedAt) {

  private static final Set<String> SIDES = Set.of("left", "right", "both");

  public static Injury record(
      UUID gymId,
      UUID clientId,
      String regionCode,
      String side,
      String statusCode,
      String notes,
      LocalDate startedOn) {
    BodyRegion region = BodyRegion.fromCode(regionCode);
    InjuryStatus status =
        statusCode == null ? InjuryStatus.ACTIVE : InjuryStatus.fromCode(statusCode);
    Instant now = Instant.now();
    return new Injury(
        UUID.randomUUID(),
        gymId,
        clientId,
        region,
        checkedSide(side),
        status,
        notes,
        startedOn,
        null,
        now,
        now);
  }

  /** Applies only the fields that were sent. Resolving stamps the date; reopening clears it. */
  public Injury change(
      String newSide, String newStatus, String newNotes, LocalDate newStartedOn, LocalDate today) {
    InjuryStatus status = newStatus == null ? this.status : InjuryStatus.fromCode(newStatus);
    LocalDate resolved = resolvedOn;
    if (status == InjuryStatus.RESOLVED && resolved == null) {
      resolved = today;
    } else if (status != InjuryStatus.RESOLVED) {
      resolved = null;
    }
    return new Injury(
        id,
        gymId,
        clientId,
        region,
        newSide == null ? side : checkedSide(newSide),
        status,
        newNotes == null ? notes : newNotes,
        newStartedOn == null ? startedOn : newStartedOn,
        resolved,
        createdAt,
        Instant.now());
  }

  private static String checkedSide(String side) {
    if (side != null && !SIDES.contains(side)) {
      throw DomainException.unprocessable("The side must be left, right or both.");
    }
    return side;
  }
}
