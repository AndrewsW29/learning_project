package com.gym.compliance.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.gym.compliance.domain.DeviceToken;
import com.gym.compliance.domain.DeviceTokenRepository;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationKind;
import com.gym.compliance.domain.NotificationRepository;
import com.gym.shared.domain.DomainException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotifierTest {

  private static final UUID GYM = UUID.randomUUID();
  private static final UUID USER = UUID.randomUUID();

  static class Notifications implements NotificationRepository {
    final List<Notification> saved = new ArrayList<>();

    @Override
    public void append(Notification notification) {
      saved.add(notification);
    }

    @Override
    public List<Notification> list(UUID userId, boolean unreadOnly, Cursor after, int limit) {
      return List.of();
    }

    @Override
    public Optional<Notification> markRead(UUID userId, UUID id) {
      return Optional.empty();
    }
  }

  static class Tokens implements DeviceTokenRepository {
    final List<DeviceToken> tokens = new ArrayList<>();

    @Override
    public List<DeviceToken> tokensOf(UUID userId) {
      return tokens;
    }

    @Override
    public boolean register(UUID userId, UUID tokenId, String platform, String token) {
      return true;
    }
  }

  static class Gateway implements PushGateway {
    final List<String> pushed = new ArrayList<>();
    boolean failing;

    @Override
    public void send(DeviceToken token, String title, String body) {
      if (failing) {
        throw new IllegalStateException("push service down");
      }
      pushed.add(token.platform() + ":" + token.token());
    }
  }

  private final Notifications notifications = new Notifications();
  private final Tokens tokens = new Tokens();
  private final Gateway gateway = new Gateway();
  private final Notifier notifier = new Notifier(notifications, tokens, gateway);

  private Notification draft() {
    return Notification.draft(
        GYM,
        USER,
        NotificationKind.INJURY_RECORDED,
        "New injury",
        "Chris recorded an injury",
        "client_injuries",
        UUID.randomUUID());
  }

  @Test
  void keepsAnInAppRecordAndPushesToEveryPhone() {
    tokens.tokens.add(new DeviceToken(UUID.randomUUID(), "ios", "t1"));
    tokens.tokens.add(new DeviceToken(UUID.randomUUID(), "android", "t2"));

    notifier.notify(draft());

    assertThat(notifications.saved).hasSize(1);
    assertThat(gateway.pushed).containsExactly("ios:t1", "android:t2");
  }

  @Test
  void aFailingPushNeverLosesTheInAppRecord() {
    tokens.tokens.add(new DeviceToken(UUID.randomUUID(), "ios", "t1"));
    gateway.failing = true;

    notifier.notify(draft());

    assertThat(notifications.saved).hasSize(1);
  }

  @Test
  void worksWithoutAnyRegisteredPhone() {
    notifier.notify(draft());

    assertThat(notifications.saved).hasSize(1);
    assertThat(gateway.pushed).isEmpty();
  }

  @Test
  void aNotificationNeedsATitleAndBody() {
    assertThatThrownBy(
            () ->
                Notification.draft(
                    GYM, USER, NotificationKind.STAFF_INVITED, " ", "body", null, null))
        .isInstanceOf(DomainException.class);
    assertThatThrownBy(
            () ->
                Notification.draft(
                    GYM, USER, NotificationKind.STAFF_INVITED, "title", "", null, null))
        .isInstanceOf(DomainException.class);
  }
}
