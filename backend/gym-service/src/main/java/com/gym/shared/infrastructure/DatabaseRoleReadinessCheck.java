package com.gym.shared.infrastructure;

import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.health.HealthCheck;
import org.eclipse.microprofile.health.HealthCheckResponse;
import org.eclipse.microprofile.health.Readiness;

/** Reports not-ready when the app connects with a role that would switch tenant isolation off. */
@Readiness
@ApplicationScoped
public class DatabaseRoleReadinessCheck implements HealthCheck {

  private static final String NAME = "Database role isolates tenants";

  private final AgroalDataSource dataSource;
  private final boolean required;

  public DatabaseRoleReadinessCheck(
      AgroalDataSource dataSource,
      @ConfigProperty(name = "gym.security.require-non-owner-db-role", defaultValue = "false")
          boolean required) {
    this.dataSource = dataSource;
    this.required = required;
  }

  @Override
  public HealthCheckResponse call() {
    if (!required) {
      return HealthCheckResponse.named(NAME).up().withData("enforced", false).build();
    }
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement();
        ResultSet row =
            statement.executeQuery(
                "select rolsuper, rolbypassrls from pg_roles where rolname = current_user")) {
      row.next();
      boolean safe = DatabaseRolePolicy.isSafe(row.getBoolean(1), row.getBoolean(2));
      return HealthCheckResponse.named(NAME).status(safe).withData("enforced", true).build();
    } catch (SQLException e) {
      return HealthCheckResponse.named(NAME).down().build();
    }
  }
}
