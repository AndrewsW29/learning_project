package com.gym.compliance.domain;

import java.util.Locale;

/** Events that notify someone. Codes match the database check on notifications.kind. */
public enum NotificationKind {
  INJURY_RECORDED,
  RECOMMENDATION_APPROVED,
  STAFF_INVITED,
  DATA_REQUEST_UPDATE;

  public String code() {
    return name().toLowerCase(Locale.ROOT);
  }

  public static NotificationKind fromCode(String code) {
    return valueOf(code.toUpperCase(Locale.ROOT));
  }
}
