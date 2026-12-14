package com.gym.shared.infrastructure;

/** A database role only isolates tenants if it cannot bypass row-level security. */
public final class DatabaseRolePolicy {

  private DatabaseRolePolicy() {}

  public static boolean isSafe(boolean superuser, boolean bypassRls) {
    return !superuser && !bypassRls;
  }
}
