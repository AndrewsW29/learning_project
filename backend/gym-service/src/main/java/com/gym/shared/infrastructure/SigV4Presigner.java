package com.gym.shared.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** AWS Signature Version 4 query signing for S3-compatible storage (S3, MinIO). */
public final class SigV4Presigner {

  private static final String ALGORITHM = "AWS4-HMAC-SHA256";
  private static final DateTimeFormatter DATE_TIME =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);
  private static final DateTimeFormatter DATE =
      DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

  private final String accessKey;
  private final String secretKey;
  private final String region;

  public SigV4Presigner(String accessKey, String secretKey, String region) {
    this.accessKey = accessKey;
    this.secretKey = secretKey;
    this.region = region;
  }

  /** Returns the query string (with signature) to append to the object URL. */
  public String signedQuery(
      String method, String host, String path, Instant now, int expiresSeconds) {
    String dateTime = DATE_TIME.format(now);
    String date = DATE.format(now);
    String scope = date + "/" + region + "/s3/aws4_request";
    String query =
        "X-Amz-Algorithm="
            + ALGORITHM
            + "&X-Amz-Credential="
            + encode(accessKey + "/" + scope)
            + "&X-Amz-Date="
            + dateTime
            + "&X-Amz-Expires="
            + expiresSeconds
            + "&X-Amz-SignedHeaders=host";
    String canonical =
        method
            + "\n"
            + encodePath(path)
            + "\n"
            + query
            + "\nhost:"
            + host
            + "\n\nhost\nUNSIGNED-PAYLOAD";
    String toSign = ALGORITHM + "\n" + dateTime + "\n" + scope + "\n" + sha256Hex(canonical);
    return query + "&X-Amz-Signature=" + hmacHex(signingKey(date), toSign);
  }

  static String encodePath(String path) {
    return Arrays.stream(path.split("/", -1))
        .map(SigV4Presigner::encode)
        .collect(Collectors.joining("/"));
  }

  static String encode(String value) {
    StringBuilder out = new StringBuilder();
    for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
      char c = (char) Byte.toUnsignedInt(b);
      boolean unreserved =
          c >= 'A' && c <= 'Z'
              || c >= 'a' && c <= 'z'
              || c >= '0' && c <= '9'
              || c == '-'
              || c == '_'
              || c == '.'
              || c == '~';
      if (unreserved) {
        out.append(c);
      } else {
        out.append('%').append(String.format("%02X", Byte.toUnsignedInt(b)));
      }
    }
    return out.toString();
  }

  private byte[] signingKey(String date) {
    byte[] dateKey = hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), date);
    byte[] regionKey = hmac(dateKey, region);
    byte[] serviceKey = hmac(regionKey, "s3");
    return hmac(serviceKey, "aws4_request");
  }

  private static String hmacHex(byte[] key, String data) {
    return HexFormat.of().formatHex(hmac(key, data));
  }

  private static byte[] hmac(byte[] key, String data) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(key, "HmacSHA256"));
      return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HMAC-SHA256 is not available", e);
    }
  }

  private static String sha256Hex(String data) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8)));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("SHA-256 is not available", e);
    }
  }
}
