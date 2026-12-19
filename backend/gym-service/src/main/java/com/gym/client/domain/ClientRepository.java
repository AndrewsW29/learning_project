package com.gym.client.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClientRepository {

  /** Where the next page starts (newest first). */
  record Cursor(Instant createdAt, UUID id) {}

  /** Which clients a caller asks for. */
  record Filter(String query, String membershipStatus, UUID staffMembershipId) {}

  /**
   * Creates the client (user, membership and profile) and returns the new client id. A person who
   * is already a client of the gym raises a conflict. The creator is assigned when they are a
   * trainer or nutritionist of the gym.
   */
  UUID create(UUID gymId, UUID creatorUserId, Client.NewClient client);

  Optional<Client> find(UUID gymId, UUID clientId);

  /** Clients the caller may see (a gym admin: all; staff: only the ones assigned to them). */
  List<Client> list(UUID gymId, UUID callerUserId, Filter filter, Cursor after, int limit);

  void save(Client client);

  /** Soft-deletes the profile; false when it was not there. */
  boolean softDelete(UUID gymId, UUID clientId, Instant when);
}
