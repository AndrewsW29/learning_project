package com.gym.identity.domain;

import java.time.Instant;
import java.util.UUID;

/** A person's role in one gym. Roles live here, not on the user. */
public record Membership(
    UUID id,
    UUID gymId,
    UUID userId,
    String role,
    String status,
    Instant joinedAt,
    Instant endedAt,
    Instant createdAt,
    Instant updatedAt) {}
