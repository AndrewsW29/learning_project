package com.gym.compliance.application;

import com.gym.compliance.domain.DeviceToken;
import com.gym.compliance.domain.DeviceTokenRepository;
import com.gym.compliance.domain.Notification;
import com.gym.compliance.domain.NotificationRepository;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/** Tells a person something: always an in-app record, plus a phone alert when they have phones. */
@ApplicationScoped
public class Notifier {

  private static final Logger LOG = Logger.getLogger(Notifier.class);

  private final NotificationRepository notifications;
  private final DeviceTokenRepository devices;
  private final PushGateway push;

  public Notifier(
      NotificationRepository notifications, DeviceTokenRepository devices, PushGateway push) {
    this.notifications = notifications;
    this.devices = devices;
    this.push = push;
  }

  public void notify(Notification notification) {
    notifications.append(notification);
    for (DeviceToken device : devices.tokensOf(notification.userId())) {
      try {
        push.send(device, notification.title(), notification.body());
      } catch (RuntimeException e) {
        // The in-app record is already saved; a failed alert must never undo it. Log no personal
        // data.
        LOG.warnf("Push to a %s phone failed: %s", device.platform(), e.getClass().getSimpleName());
      }
    }
  }
}
