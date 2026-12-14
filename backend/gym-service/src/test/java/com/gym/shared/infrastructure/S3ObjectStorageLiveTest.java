package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.gym.shared.application.SignedLink;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Clock;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Talks to the storage container from backend/docker-compose.yml. Off by default; run with
 * GYM_STORAGE_LIVE=1 after `docker-compose up -d storage`.
 */
@EnabledIfEnvironmentVariable(named = "GYM_STORAGE_LIVE", matches = "1")
class S3ObjectStorageLiveTest {

  private static final String ENDPOINT = "http://localhost:9000";
  private static final String BUCKET = "gym-private";
  private final HttpClient http = HttpClient.newHttpClient();
  private final S3ObjectStorage storage =
      new S3ObjectStorage(
          ENDPOINT, BUCKET, "us-east-1", "gymdev", "gymdev-secret", Clock.systemUTC());

  private int send(String method, String url, byte[] body) throws Exception {
    var builder = HttpRequest.newBuilder(URI.create(url));
    builder.method(
        method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(body));
    return http.send(builder.build(), BodyHandlers.discarding()).statusCode();
  }

  private void ensureBucket() throws Exception {
    var presigner = new SigV4Presigner("gymdev", "gymdev-secret", "us-east-1");
    String query = presigner.signedQuery("PUT", "localhost:9000", "/" + BUCKET, Instant.now(), 60);
    int status = send("PUT", ENDPOINT + "/" + BUCKET + "?" + query, null);
    assertThat(status).isIn(200, 409);
  }

  @Test
  void uploadThenViewWithSignedLinksAndRefuseATamperedOne() throws Exception {
    ensureBucket();
    String key = "photos/live-check-" + System.nanoTime() + ".txt";

    assertThat(send("PUT", storage.uploadLink(key, SignedLink.PHOTO_TTL).url(), "hello".getBytes()))
        .isEqualTo(200);

    String view = storage.viewLink(key, SignedLink.PHOTO_TTL).url();
    var response =
        http.send(HttpRequest.newBuilder(URI.create(view)).build(), BodyHandlers.ofString());
    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body()).isEqualTo("hello");

    String tampered = view.replaceAll("X-Amz-Signature=[0-9a-f]{4}", "X-Amz-Signature=0000");
    assertThat(send("GET", tampered, null)).isIn(401, 403);
    assertThat(send("GET", ENDPOINT + "/" + BUCKET + "/" + key, null)).isIn(401, 403);
  }
}
