package com.gym.compliance.domain;

import java.util.UUID;

/** A phone that can receive alerts for its owner. */
public record DeviceToken(UUID id, String platform, String token) {}
