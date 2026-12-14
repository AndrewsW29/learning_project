package com.gym.shared.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class SigV4PresignerTest {

  // Example from the AWS documentation: "Authenticating Requests: Using Query Parameters".
  private static final String ACCESS_KEY = "AKIAIOSFODNN7EXAMPLE";
  private static final String SECRET = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY";

  @Test
  void matchesTheAwsDocumentedSignature() {
    var presigner = new SigV4Presigner(ACCESS_KEY, SECRET, "us-east-1");

    String query =
        presigner.signedQuery(
            "GET",
            "examplebucket.s3.amazonaws.com",
            "/test.txt",
            Instant.parse("2013-05-24T00:00:00Z"),
            86_400);

    assertThat(query)
        .contains(
            "X-Amz-Signature=aeeed9bbccd4d02ee5c0109b86d86835f995330da4c265957d157751f604d404")
        .contains("X-Amz-Expires=86400")
        .contains("X-Amz-SignedHeaders=host")
        .contains(
            "X-Amz-Credential=AKIAIOSFODNN7EXAMPLE%2F20130524%2Fus-east-1%2Fs3%2Faws4_request");
  }

  @Test
  void aDifferentMethodGivesADifferentSignature() {
    var presigner = new SigV4Presigner(ACCESS_KEY, SECRET, "us-east-1");
    Instant at = Instant.parse("2013-05-24T00:00:00Z");

    String get = presigner.signedQuery("GET", "h.example", "/a", at, 300);
    String put = presigner.signedQuery("PUT", "h.example", "/a", at, 300);

    assertThat(get).isNotEqualTo(put);
  }

  @Test
  void encodesSpecialCharactersInTheKey() {
    var presigner = new SigV4Presigner(ACCESS_KEY, SECRET, "us-east-1");

    assertThat(SigV4Presigner.encodePath("/photos/front view+1.jpg"))
        .isEqualTo("/photos/front%20view%2B1.jpg");
  }
}
