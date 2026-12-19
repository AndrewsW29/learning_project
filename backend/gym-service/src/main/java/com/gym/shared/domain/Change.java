package com.gym.shared.domain;

/** A field of a partial update: either left alone or set (possibly to null, which clears it). */
public record Change<T>(boolean sent, T value) {

  public static <T> Change<T> keep() {
    return new Change<>(false, null);
  }

  public static <T> Change<T> set(T value) {
    return new Change<>(true, value);
  }

  /** The new value when sent, otherwise the current one. */
  public T or(T current) {
    return sent ? value : current;
  }
}
