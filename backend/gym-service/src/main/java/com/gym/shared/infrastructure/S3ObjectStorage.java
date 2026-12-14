package com.gym.shared.infrastructure;

import com.gym.shared.application.ObjectStorage;
import com.gym.shared.application.SignedLink;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Signed links for any S3-compatible store (MinIO in development, S3 or similar in production). */
@ApplicationScoped
public class S3ObjectStorage implements ObjectStorage {

  private final URI endpoint;
  private final String bucket;
  private final SigV4Presigner presigner;
  private final Clock clock;

  @Inject
  public S3ObjectStorage(
      @ConfigProperty(name = "gym.storage.endpoint", defaultValue = "http://localhost:9000")
          String endpoint,
      @ConfigProperty(name = "gym.storage.bucket", defaultValue = "gym-private") String bucket,
      @ConfigProperty(name = "gym.storage.region", defaultValue = "us-east-1") String region,
      @ConfigProperty(name = "gym.storage.access-key", defaultValue = "unset") String accessKey,
      @ConfigProperty(name = "gym.storage.secret-key", defaultValue = "unset") String secretKey) {
    this(endpoint, bucket, region, accessKey, secretKey, Clock.systemUTC());
  }

  S3ObjectStorage(
      String endpoint,
      String bucket,
      String region,
      String accessKey,
      String secretKey,
      Clock clock) {
    this.endpoint = URI.create(endpoint);
    this.bucket = bucket;
    this.presigner = new SigV4Presigner(accessKey, secretKey, region);
    this.clock = clock;
  }

  @Override
  public SignedLink uploadLink(String key, Duration lifetime) {
    return link("PUT", key, lifetime);
  }

  @Override
  public SignedLink viewLink(String key, Duration lifetime) {
    return link("GET", key, lifetime);
  }

  private SignedLink link(String method, String key, Duration lifetime) {
    String path = "/" + bucket + "/" + key;
    int seconds = (int) lifetime.toSeconds();
    String query = presigner.signedQuery(method, host(), path, clock.instant(), seconds);
    String url =
        endpoint.getScheme() + "://" + host() + SigV4Presigner.encodePath(path) + "?" + query;
    return SignedLink.valid(url, lifetime, clock);
  }

  private String host() {
    return endpoint.getPort() < 0
        ? endpoint.getHost()
        : endpoint.getHost() + ":" + endpoint.getPort();
  }
}
