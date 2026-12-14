package com.gym.shared.infrastructure;

import io.quarkus.logging.LoggingFilter;
import java.text.MessageFormat;
import java.util.logging.Filter;
import java.util.logging.LogRecord;

/** Masks personal and health values in every log line before it is written. */
@LoggingFilter(name = "redact")
public class RedactingLogFilter implements Filter {

  @Override
  public boolean isLoggable(LogRecord record) {
    String message = record.getMessage();
    if (message == null) {
      return true;
    }
    Object[] parameters = record.getParameters();
    String text =
        parameters == null || parameters.length == 0 ? message : format(message, parameters);
    record.setMessage(LogRedactor.mask(text));
    record.setParameters(null);
    return true;
  }

  private static String format(String message, Object[] parameters) {
    try {
      return MessageFormat.format(message, parameters);
    } catch (IllegalArgumentException e) {
      return message;
    }
  }
}
