package com.gym.compliance.infrastructure;

import com.gym.compliance.application.PushGateway;
import com.gym.compliance.domain.DeviceToken;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

/**
 * Stand-in for APNs and FCM until their credentials exist. It only records that a push would be
 * sent (never the title, body or token, which can be personal) so the flow can be tested end to
 * end.
 */
@ApplicationScoped
public class LoggingPushGateway implements PushGateway {

  private static final Logger LOG = Logger.getLogger(LoggingPushGateway.class);

  @Override
  public void send(DeviceToken token, String title, String body) {
    LOG.infof("Would send a push to a %s phone", token.platform());
  }
}
