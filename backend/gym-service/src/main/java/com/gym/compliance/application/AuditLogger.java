package com.gym.compliance.application;

import com.gym.compliance.domain.AuditEntry;
import com.gym.compliance.domain.AuditLogRepository;
import jakarta.enterprise.context.ApplicationScoped;

/** Records who accessed what. Every staff read of client data goes through here. */
@ApplicationScoped
public class AuditLogger {

  private final AuditLogRepository repository;

  public AuditLogger(AuditLogRepository repository) {
    this.repository = repository;
  }

  public void record(AuditEntry entry) {
    repository.append(entry);
  }
}
