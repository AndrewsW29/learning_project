package com.gym.compliance.application;

import com.gym.compliance.domain.DeviceToken;

/** Port to the phone alert services (APNs for iOS, FCM for Android). */
public interface PushGateway {

  void send(DeviceToken token, String title, String body);
}
