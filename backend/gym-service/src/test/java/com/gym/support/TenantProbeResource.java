package com.gym.support;

import io.agroal.api.AgroalDataSource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

/** Test-only endpoints that exercise the tenant filter and row-level security. */
@Path("/gyms/{gym_id}/_probe")
@Produces("application/json")
public class TenantProbeResource {

  @Inject AgroalDataSource dataSource;

  @GET
  public Map<String, String> ping(@PathParam("gym_id") String gymId) {
    return Map.of("gym_id", gymId);
  }

  @GET
  @Path("/admin-only")
  @RolesAllowed("gym_admin")
  public Map<String, String> adminOnly() {
    return Map.of("ok", "admin");
  }

  /** Counts the gyms a non-owner database role can see for this request's gym. */
  @GET
  @Path("/visible-gyms")
  public Map<String, Integer> visibleGyms() throws SQLException {
    try (Connection connection = dataSource.getConnection();
        Statement statement = connection.createStatement()) {
      statement.execute("set role gym_app");
      try (ResultSet rows = statement.executeQuery("select count(*) from gyms")) {
        rows.next();
        int count = rows.getInt(1);
        statement.execute("reset role");
        return Map.of("count", count);
      }
    }
  }
}
