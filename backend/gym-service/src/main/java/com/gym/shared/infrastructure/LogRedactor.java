package com.gym.shared.infrastructure;

import java.util.regex.Pattern;

/** Masks personal and health values before they reach a log line. */
public final class LogRedactor {

  private static final String MASK = "***";
  private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
  private static final Pattern SENSITIVE_PAIR =
      Pattern.compile(
          "(?i)\\b(weight|height|body_fat|birth_date|name|email|answers|injury|password|token)"
              + "(\"?\\s*[:=]\\s*)(\"[^\"]*\"|[^,;\\s}]+)");

  private LogRedactor() {}

  public static String mask(String text) {
    if (text == null) {
      return null;
    }
    String masked = SENSITIVE_PAIR.matcher(text).replaceAll("$1$2" + MASK);
    return EMAIL.matcher(masked).replaceAll(MASK);
  }
}
