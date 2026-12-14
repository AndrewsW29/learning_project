package com.gym.compliance.domain;

/** Port for storing audit entries. Entries are only ever added. */
public interface AuditLogRepository {

  void append(AuditEntry entry);
}
