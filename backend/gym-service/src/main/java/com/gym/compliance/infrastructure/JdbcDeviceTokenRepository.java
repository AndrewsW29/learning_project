package com.gym.compliance.infrastructure;

import com.gym.compliance.domain.DeviceToken;
import com.gym.compliance.domain.DeviceTokenRepository;
import com.gym.shared.domain.DomainException;
import io.agroal.api.AgroalDataSource;
import jakarta.enterprise.context.ApplicationScoped;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class JdbcDeviceTokenRepository implements DeviceTokenRepository {

  private final AgroalDataSource dataSource;

  public JdbcDeviceTokenRepository(AgroalDataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Override
  public List<DeviceToken> tokensOf(UUID userId) {
    String sql =
        "select id, platform, token from device_tokens where user_id = ? order by created_at";
    try (Connection c = dataSource.getConnection();
        PreparedStatement s = c.prepareStatement(sql)) {
      s.setObject(1, userId);
      List<DeviceToken> tokens = new ArrayList<>();
      try (ResultSet rs = s.executeQuery()) {
        while (rs.next()) {
          tokens.add(
              new DeviceToken(
                  rs.getObject("id", UUID.class), rs.getString("platform"), rs.getString("token")));
        }
      }
      return tokens;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not read device tokens", e);
    }
  }

  @Override
  public boolean register(UUID userId, UUID tokenId, String platform, String token) {
    try (Connection c = dataSource.getConnection()) {
      UUID owner = ownerOf(c, tokenId);
      if (owner != null && !owner.equals(userId)) {
        throw DomainException.notFound("Resource not found.");
      }
      // A phone that signs in as someone else moves to them: the same token never stays with two
      // people.
      try (PreparedStatement drop =
          c.prepareStatement(
              "delete from device_tokens where platform = ? and token = ? and id <> ?")) {
        int position = 0;
        drop.setString(++position, platform);
        drop.setString(++position, token);
        drop.setObject(++position, tokenId);
        drop.executeUpdate();
      }
      String upsert =
          "insert into device_tokens (id, user_id, platform, token) values (?, ?, ?, ?) "
              + "on conflict (id) do update set platform = excluded.platform, token = excluded.token, updated_at = now()";
      try (PreparedStatement s = c.prepareStatement(upsert)) {
        int i = 0;
        s.setObject(++i, tokenId);
        s.setObject(++i, userId);
        s.setString(++i, platform);
        s.setString(++i, token);
        s.executeUpdate();
      }
      return owner == null;
    } catch (SQLException e) {
      throw new IllegalStateException("Could not register the device", e);
    }
  }

  private static UUID ownerOf(Connection c, UUID tokenId) throws SQLException {
    try (PreparedStatement s =
        c.prepareStatement("select user_id from device_tokens where id = ?")) {
      s.setObject(1, tokenId);
      try (ResultSet rs = s.executeQuery()) {
        return rs.next() ? rs.getObject(1, UUID.class) : null;
      }
    }
  }
}
