package com.gym.shared.infrastructure;

import com.gym.shared.application.TenantContext;
import io.agroal.api.AgroalPoolInterceptor;
import io.quarkus.arc.Arc;
import io.quarkus.arc.Unremovable;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Tells PostgreSQL which gym a connection works for, so row-level security isolates tenants. */
@ApplicationScoped
@Unremovable
public class TenantConnectionInterceptor implements AgroalPoolInterceptor {

  private static final String SET_GYM = "select set_config('app.current_gym_id', ?, false)";

  @Override
  public void onConnectionAcquire(Connection connection) {
    String gym = "";
    var requests = Arc.container().requestContext();
    if (requests.isActive()) {
      gym =
          Arc.container()
              .instance(TenantContext.class)
              .get()
              .gymId()
              .map(Object::toString)
              .orElse("");
    }
    apply(connection, gym);
  }

  @Override
  public void onConnectionReturn(Connection connection) {
    apply(connection, "");
  }

  private static void apply(Connection connection, String gym) {
    try (PreparedStatement statement = connection.prepareStatement(SET_GYM)) {
      statement.setString(1, gym);
      statement.execute();
    } catch (SQLException e) {
      throw new IllegalStateException("Could not set the gym on the database session", e);
    }
  }
}
