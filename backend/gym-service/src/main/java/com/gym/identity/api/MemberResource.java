package com.gym.identity.api;

import com.gym.identity.application.MemberService;
import com.gym.identity.domain.Member;
import com.gym.identity.domain.MemberRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;

/** A gym's members. Field names follow the Membership schemas in docs/swagger/openapi.yaml. */
@Path("/gyms/{gym_id}/members")
@Produces("application/json")
public class MemberResource {

  private final MemberService members;

  public MemberResource(MemberService members) {
    this.members = members;
  }

  public record MembershipInvite(
      @NotBlank String role, @NotBlank @Email String email, @NotBlank String fullName) {}

  public record MembershipUpdate(String role, String status, Instant endedAt) {}

  /** The person inside a membership: just enough to show who they are. */
  public record Person(
      UUID id, String email, String fullName, String preferredName, String phone) {}

  public record MemberView(
      UUID id,
      UUID gymId,
      UUID userId,
      String role,
      String status,
      Instant joinedAt,
      Instant endedAt,
      Instant createdAt,
      Instant updatedAt,
      Person user) {

    static MemberView of(Member m) {
      return new MemberView(
          m.id(),
          m.gymId(),
          m.userId(),
          m.role(),
          m.status(),
          m.joinedAt(),
          m.endedAt(),
          m.createdAt(),
          m.updatedAt(),
          new Person(m.userId(), m.email(), m.fullName(), m.preferredName(), m.phone()));
    }
  }

  @GET
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST})
  public CursorPage<MemberView> list(
      @PathParam("gym_id") UUID gymId,
      @QueryParam("role") String role,
      @QueryParam("status") String status,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    MemberRepository.Cursor after =
        decoded == null ? null : new MemberRepository.Cursor(decoded.createdAt(), decoded.id());
    CursorPage<Member> page =
        CursorPage.of(
            members.list(gymId, role, status, after, pageSize + 1),
            pageSize,
            m -> new CursorPage.Cursor(m.createdAt(), m.id()));
    return new CursorPage<>(page.data().stream().map(MemberView::of).toList(), page.pagination());
  }

  @POST
  @RolesAllowed(Roles.GYM_ADMIN)
  public Response invite(@PathParam("gym_id") UUID gymId, @Valid MembershipInvite input) {
    Member invited = members.invite(gymId, input.email(), input.fullName(), input.role());
    return Response.created(URI.create("/v1/gyms/" + gymId + "/members/" + invited.id()))
        .entity(MemberView.of(invited))
        .build();
  }

  @GET
  @Path("/{membership_id}")
  @RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST})
  public MemberView get(
      @PathParam("gym_id") UUID gymId, @PathParam("membership_id") UUID membershipId) {
    return MemberView.of(members.get(gymId, membershipId));
  }

  @PATCH
  @Path("/{membership_id}")
  @RolesAllowed(Roles.GYM_ADMIN)
  public MemberView update(
      @PathParam("gym_id") UUID gymId,
      @PathParam("membership_id") UUID membershipId,
      MembershipUpdate input) {
    if (input == null
        || (input.role() == null && input.status() == null && input.endedAt() == null)) {
      throw DomainException.badRequest("Send at least one field to change.");
    }
    return MemberView.of(
        members.update(
            gymId, membershipId, new Member.Change(input.role(), input.status(), input.endedAt())));
  }
}
