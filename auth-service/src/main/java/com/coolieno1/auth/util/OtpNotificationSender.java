
package com.coolieno1.auth.service;

import com.coolieno1.auth.enums.OtpChannel;

public interface OtpNotificationSender {

    void sendOtp(
            OtpChannel channel,
            String destination,
            String otp
    );
}
