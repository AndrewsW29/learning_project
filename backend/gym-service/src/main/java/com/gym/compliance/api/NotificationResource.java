package com.gym.compliance.api;

import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationRepository;
import com.gym.shared.api.Paging;
import com.gym.shared.application.CurrentUser;
import com.gym.shared.domain.DomainException;
import com.gym.shared.domain.Roles;
import com.gym.shared.infrastructure.CursorPage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.eclipse.microprofile.jwt.JsonWebToken;

/** The signed-in person's notifications in this gym (the in-app list on web, iOS and Android). */
@Path("/gyms/{gym_id}/notifications")
@Produces("application/json")
@RolesAllowed({Roles.GYM_ADMIN, Roles.TRAINER, Roles.NUTRITIONIST, Roles.CLIENT})
public class NotificationResource {

  private final NotificationRepository notifications;
  private final CurrentUser currentUser;
  private final JsonWebToken jwt;

  public NotificationResource(
      NotificationRepository notifications, CurrentUser currentUser, JsonWebToken jwt) {
    this.notifications = notifications;
    this.currentUser = currentUser;
    this.jwt = jwt;
  }

  /** What the app receives for one notification (field names follow the OpenAPI contract). */
  public record NotificationView(
      UUID id,
      UUID gymId,
      String kind,
      String title,
      String body,
      String relatedType,
      UUID relatedId,
      Instant createdAt,
      Instant readAt) {

    static NotificationView of(Notification n) {
      return new NotificationView(
          n.id(),
          n.gymId(),
          n.kind().code(),
          n.title(),
          n.body(),
          n.relatedType(),
          n.relatedId(),
          n.createdAt(),
          n.readAt());
    }
  }

  @GET
  public CursorPage<NotificationView> list(
      @PathParam("gym_id") UUID gymId,
      @QueryParam("unread") boolean unread,
      @QueryParam("limit") Integer limit,
      @QueryParam("cursor") String cursor) {
    int pageSize = Paging.limit(limit);
    CursorPage.Cursor decoded = Paging.cursor(cursor);
    NotificationRepository.Cursor after =
        decoded == null
            ? null
            : new NotificationRepository.Cursor(decoded.createdAt(), decoded.id());
    List<Notification> rows =
        notifications.list(currentUser.idFor(jwt.getSubject()), unread, after, pageSize + 1);
    CursorPage<Notification> page =
        CursorPage.of(rows, pageSize, n -> new CursorPage.Cursor(n.createdAt(), n.id()));
    return new CursorPage<>(
        page.data().stream().map(NotificationView::of).toList(), page.pagination());
  }

  @POST
  @Path("/{notification_id}/read")
  public NotificationView markRead(
      @PathParam("gym_id") UUID gymId, @PathParam("notification_id") UUID notificationId) {
    return notifications
        .markRead(currentUser.idFor(jwt.getSubject()), notificationId)
        .map(NotificationView::of)
        .orElseThrow(() -> DomainException.notFound("Resource not found."));
  }
}
