package com.gym.identity.application;

import com.gym.compliance.application.Notifier;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationKind;
import com.gym.identity.domain.Gym;
import com.gym.identity.domain.GymRepository;
import com.gym.identity.domain.Member;
import com.gym.identity.domain.MemberRepository;
import com.gym.shared.domain.DomainException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/** Inviting, listing and changing a gym's members. Who may do what is decided at the API. */
@ApplicationScoped
public class MemberService {

  private static final String ENTITY = "gym_memberships";

  private final MemberRepository members;
  private final GymRepository gyms;
  private final Notifier notifier;
  private final Clock clock;

  @Inject
  public MemberService(MemberRepository members, GymRepository gyms, Notifier notifier) {
    this(members, gyms, notifier, Clock.systemUTC());
  }

  MemberService(MemberRepository members, GymRepository gyms, Notifier notifier, Clock clock) {
    this.members = members;
    this.gyms = gyms;
    this.notifier = notifier;
    this.clock = clock;
  }

  public Member invite(UUID gymId, String email, String fullName, String role) {
    String staffRole = Member.staffRole(role);
    String address = Member.emailOf(email);
    if (fullName == null || fullName.isBlank()) {
      throw DomainException.invalidField("full_name", "Enter the person's name.");
    }
    Member invited = members.invite(gymId, address, fullName.strip(), staffRole);
    String gymName = gyms.find(gymId).map(Gym::name).orElse("your gym");
    notifier.notify(
        Notification.draft(
            gymId,
            invited.userId(),
            NotificationKind.STAFF_INVITED,
            "You have been invited",
            "You are invited to " + gymName + " as " + staffRole.replace('_', ' ') + ".",
            ENTITY,
            invited.id()));
    return invited;
  }

  public List<Member> list(
      UUID gymId, String role, String status, MemberRepository.Cursor after, int limit) {
    Member.statusOf(status);
    return members.list(gymId, role, status, after, limit);
  }

  public Member get(UUID gymId, UUID membershipId) {
    return members
        .find(gymId, membershipId)
        .orElseThrow(() -> DomainException.notFound("Resource not found."));
  }

  public Member update(UUID gymId, UUID membershipId, Member.Change change) {
    Member updated = get(gymId, membershipId).change(change, clock.instant());
    members.save(updated);
    return updated;
  }
}
